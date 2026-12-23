// Peanuts Co-op, discovery: DNS-SD on the LAN. A hosting node registers a random instance of the protocol's
// service type (COOP_SERVICE) with its control port and a TXT record: p = the coop protocol, b = main's build ID (16 hex digits, "-" unknown), m = the mods
// fingerprint, a = the host's best LAN IPv4, x = its other LAN IPv4s, comma-separated (a PC on two networks, such as Wi-Fi and a phone's USB link).
// Nothing else is published: no player, town or computer names. A scanning node browses for the type and turns each instance into an address and
// port: of the responder's A record and the TXT's addresses, the first on one of its own subnets (else the first), the others tried in turn.
// Backends: Apple dns_sd (macOS, iOS: one shared connection to mDNSResponder that the I/O thread polls; unicast and Bonjour need no multicast
// entitlement), Windows 10 1809+ DnsServiceRegister / DnsServiceBrowse (asynchronous, callbacks on system threads, loaded from dnsapi.dll at run
// time; its browse delivers PTR, SRV and TXT records but resolves no A record for a registration on the same machine, hence a=), nothing elsewhere.
// Everything from the network is untrusted: names, TXT values, ports and addresses are checked before an entry is kept, an entry only names a host
// to try, and the control link checks its WELCOME and every NetworkInfo again (coop_mpnet.c, coop_ldn.c).
#include "coop_int.h"
#include <stdio.h>

#define DISC_RETRY_MS 5000        // after a failed start
#define RESOLVE_MS 5000           // Apple: a resolve or address lookup that has not answered is dropped
#define GAI_GRACE_MS 1000         // Apple: the responder's A record gets this long before the TXT's a= is used
#define WBROWSE_REFRESH_MS 15000  // Windows: the browse is restarted (fresh answers from every live host) ...
#define WENTRY_STALE_MS 35000     // ... and an entry not reported again for this long is dropped

static int64_t now_ms(void) { return cplat_now_ms(); }

// ---------- TXT records and names (shared, tested directly) ----------
static int hexval(int ch) { return ch >= '0' && ch <= '9' ? ch - '0' : ch >= 'a' && ch <= 'f' ? ch - 'a' + 10 : ch >= 'A' && ch <= 'F' ? ch - 'A' + 10 : -1; }
static int hex16(const uint8_t *s, size_t n, uint64_t *v, char *text) {   // exactly 16 hex digits
    if (n != 16) return 0;
    uint64_t x = 0;
    for (size_t i = 0; i < 16; i++) { int h = hexval(s[i]); if (h < 0) return 0; x = x << 4 | (uint64_t)h; if (text) text[i] = "0123456789abcdef"[h]; }
    if (text) text[16] = 0;
    if (v) *v = x;
    return 1;
}
static int dotted4(const uint8_t *s, size_t n, uint32_t *ip) {
    uint32_t v = 0; size_t i = 0;
    for (int part = 0; part < 4; part++) {
        unsigned b = 0, digits = 0;
        while (i < n && s[i] >= '0' && s[i] <= '9' && digits < 3) { b = b * 10 + (unsigned)(s[i++] - '0'); digits++; }
        if (!digits || b > 255) return 0;
        v = v << 8 | b;
        if (part < 3) { if (i >= n || s[i] != '.') return 0; i++; }
    }
    if (i != n) return 0;
    *ip = v; return 1;
}
static int dotted_list(const uint8_t *s, size_t n, uint32_t *ip, int max) {   // "a.b.c.d,e.f.g.h": the count, -1 when malformed or too long
    int k = 0;
    for (size_t i = 0; i <= n;) {
        size_t j = i; while (j < n && s[j] != ',') j++;
        if (k == max || !dotted4(s + i, j - i, &ip[k])) return -1;
        k++; i = j + 1;
    }
    return k;
}
int cdisc_txt_parse(const uint8_t *t, size_t len, cdisc_entry *e) {
    int have = 0;
    e->proto = 0; e->build[0] = 0; e->mods = 0; e->txt_ip = 0; e->txt_nx = 0; e->has_txt = 0;
    if (!t || len > 1300) return 0;   // one mDNS packet's worth
    for (size_t i = 0; i < len;) {
        size_t l = t[i++];
        if (l > len - i) return 0;    // a string runs past the record
        const uint8_t *s = t + i; i += l;
        if (l < 2 || s[1] != '=') continue;
        const uint8_t *v = s + 2; size_t vl = l - 2;
        switch (s[0]) {
        case 'p': { unsigned p = 0; if (!vl || vl > 5) return 0; for (size_t k = 0; k < vl; k++) { if (v[k] < '0' || v[k] > '9') return 0; p = p * 10 + (unsigned)(v[k] - '0'); }
                    if (!p || p > 65535) return 0; e->proto = (int)p; have |= 1; break; }
        case 'b': if (vl == 1 && v[0] == '-') e->build[0] = 0; else if (!hex16(v, vl, NULL, e->build)) return 0; have |= 2; break;
        case 'm': if (!hex16(v, vl, &e->mods, NULL)) return 0; have |= 4; break;
        case 'a': if (!dotted4(v, vl, &e->txt_ip)) return 0; break;
        case 'x': if ((e->txt_nx = dotted_list(v, vl, e->txt_x, DISC_ADDRS - 1)) < 0) return 0; break;
        default: break;   // keys of later protocols
        }
    }
    e->has_txt = have == 7;
    return e->has_txt;
}
static size_t txt_put(uint8_t *out, size_t cap, size_t at, const char *kv) {
    size_t l = strlen(kv);
    if (l > 255 || at + 1 + l > cap) return at;
    out[at] = (uint8_t)l; memcpy(out + at + 1, kv, l);
    return at + 1 + l;
}
static int addr_list(char *o, size_t cap, const uint32_t *ip, int n) {   // "a.b.c.d,e.f.g.h"; the length
    size_t at = 0;
    for (int i = 0; i < n && at < cap; i++)
        at += (size_t)snprintf(o + at, cap - at, "%s%u.%u.%u.%u", i ? "," : "", ip[i] >> 24, ip[i] >> 16 & 0xFF, ip[i] >> 8 & 0xFF, ip[i] & 0xFF);
    return (int)(at < cap ? at : cap - 1);
}
size_t cdisc_txt_make(uint8_t *out, size_t cap, int proto, const char *build, uint64_t mods, const uint32_t *ip, int nip) {
    char kv[80]; size_t at = 0;
    snprintf(kv, sizeof kv, "p=%d", proto); at = txt_put(out, cap, at, kv);
    snprintf(kv, sizeof kv, "b=%s", build && build[0] ? build : "-"); at = txt_put(out, cap, at, kv);
    snprintf(kv, sizeof kv, "m=%016llx", (unsigned long long)mods); at = txt_put(out, cap, at, kv);
    if (nip > DISC_ADDRS) nip = DISC_ADDRS;
    if (nip > 0) { memcpy(kv, "a=", 2); addr_list(kv + 2, sizeof kv - 2, ip, 1); at = txt_put(out, cap, at, kv); }
    if (nip > 1) { memcpy(kv, "x=", 2); addr_list(kv + 2, sizeof kv - 2, ip + 1, nip - 1); at = txt_put(out, cap, at, kv); }
    return at;
}
int cdisc_host_addrs(const caddr *mine, int n, uint32_t route, uint32_t *out, int max) {
    int rank[64], idx[64], k = 0;
    for (int i = 0; i < n && k < 64; i++) {
        int cls = coop_addr4_class(mine[i].ip), dup = 0;
        if (cls != COOP_ADDR_PRIVATE && cls != COOP_ADDR_LINKLOCAL) continue;
        for (int j = 0; j < k; j++) dup |= mine[idx[j]].ip == mine[i].ip;
        if (dup) continue;
        rank[k] = (mine[i].is_public ? 4 : 0) + (cls == COOP_ADDR_LINKLOCAL ? 2 : 0) + (mine[i].ip != route);
        idx[k++] = i;
    }
    for (int i = 1; i < k; i++)   // stable: equals keep the system's order
        for (int j = i; j > 0 && rank[j] < rank[j - 1]; j--) { int t = rank[j]; rank[j] = rank[j - 1]; rank[j - 1] = t; t = idx[j]; idx[j] = idx[j - 1]; idx[j - 1] = t; }
    int m = k < max ? k : max;
    for (int i = 0; i < m; i++) out[i] = mine[idx[i]].ip;
    return m;
}
int cdisc_pick(const uint32_t *cand, int n, const caddr *mine, int nm) {
    for (int i = 0; i < n; i++)
        for (int j = 0; j < nm; j++)
            if (mine[j].mask && mine[j].ip != cand[i] && (mine[j].ip & mine[j].mask) == (cand[i] & mine[j].mask)) return i;
    return 0;
}
int cdisc_name_ok(const char *s, size_t max) {
    size_t k = 0;
    for (; k < max && s[k]; k++) if ((unsigned char)s[k] < 0x20 || s[k] == 0x7F) return 0;
    return k > 0 && k < max;
}

// ---------- the entry table (dlk) ----------
static void ipstr(char *o, uint32_t ip) { snprintf(o, 16, "%u.%u.%u.%u", ip >> 24, ip >> 16 & 0xFF, ip >> 8 & 0xFF, ip & 0xFF); }
// A resolved instance. txt has the TXT's fields; ip is the responder's A record (0: none). The addresses to try: the A record, a= and x=, LAN ones
// only, the first on one of this machine's subnets moved to the front. Returns 1 when kept
static int found(coop_node *n, const char *name, uint32_t ifi, uint32_t ip, uint16_t port, const cdisc_entry *txt, int timed) {
    cdisc *d = &n->disc;
    char a[16];
    uint32_t cand[DISC_ADDRS] = {0}, all[2 + DISC_ADDRS - 1] = {ip, txt->txt_ip}; int nc = 0;
    memcpy(all + 2, txt->txt_x, sizeof txt->txt_x);
    for (int i = 0; i < 2 + txt->txt_nx && nc < DISC_ADDRS; i++) {
        int dup = 0;
        for (int j = 0; j < nc; j++) dup |= cand[j] == all[i];
        if (!dup && all[i] && coop_addr_allowed(COOP_SCOPE_LAN, coop_addr4_class(all[i]))) cand[nc++] = all[i];
    }
    if (nc > 1) {
        caddr mine[16]; int nm = cplat_local_addrs(mine, 16, 0), k = cdisc_pick(cand, nc, mine, nm > 0 ? nm : 0);
        uint32_t t = cand[k]; memmove(cand + 1, cand, (size_t)k * sizeof cand[0]); cand[0] = t;
    }
    ip = nc ? cand[0] : ip ? ip : txt->txt_ip;
    if (!cdisc_name_ok(name, sizeof d->e[0].name) || !port || !txt->has_txt || !nc) {
        cplat_lock(&n->dlk); d->bad++; uint64_t k = d->bad; cplat_unlock(&n->dlk);
        ipstr(a, ip);
        if (k <= 4) coop_logf(n, "disc: an instance ignored (%s, %s:%u): not a LAN address, no port or no valid TXT record", cdisc_name_ok(name, 64) ? name : "a bad name", a, port);
        return 0;
    }
    cplat_lock(&n->dlk);
    cdisc_entry *e = NULL, *fr = NULL;
    for (int i = 0; i < DISC_MAX; i++) {
        if (!d->e[i].used) { if (!fr) fr = &d->e[i]; continue; }
        if (!strcmp(d->e[i].name, name) && (d->e[i].ifindex == ifi || !ifi || !d->e[i].ifindex)) { e = &d->e[i]; break; }
    }
    int fresh = !e || e->ip != ip || e->port != port;
    if (!e) e = fr;
    if (e) {
        cdisc_entry t = *txt;
        snprintf(t.name, sizeof t.name, "%s", name);
        t.used = 1; t.ifindex = ifi; t.ip = ip; t.port = port; t.seen = timed ? now_ms() : 0;
        memcpy(t.addrs, cand, sizeof cand); t.naddrs = nc;
        *e = t;
    }
    cplat_unlock(&n->dlk);
    ipstr(a, ip);
    if (!e) coop_logf(n, "disc: %s at %s:%u not kept: %d hosts known already", name, a, port, DISC_MAX);
    else if (fresh) coop_logf(n, "disc: found %s at %s:%u%s (coop protocol %d, build %s, mods %016llx)", name, a, port, nc > 1 ? " (and other addresses)" : "", txt->proto,
                              txt->build[0] ? txt->build : "unknown", (unsigned long long)txt->mods);
    return e != NULL;
}
static void lost(coop_node *n, const char *name, uint32_t ifi) {
    int k = 0;
    cplat_lock(&n->dlk);
    for (int i = 0; i < DISC_MAX; i++) {
        cdisc_entry *e = &n->disc.e[i];
        if (e->used && !strcmp(e->name, name) && (!ifi || !e->ifindex || e->ifindex == ifi)) { memset(e, 0, sizeof *e); k++; }
    }
    cplat_unlock(&n->dlk);
    if (k) coop_logf(n, "disc: %s is gone", name);
}
static void clear_entries(coop_node *n) { cplat_lock(&n->dlk); memset(n->disc.e, 0, sizeof n->disc.e); cplat_unlock(&n->dlk); }
// PEANUTS begin: coop_disc_set (coop.h). No TXT: the protocol, build and mods are checked when the station links, as for a configured host
int coop_disc_set(coop_node *n, const char *const *names, const uint32_t *ips, const uint16_t *ports, int count) {
    if (!n) return -1;
    cdisc_entry e[DISC_MAX]; int k = 0, was = 0;
    memset(e, 0, sizeof e);
    for (int i = 0; i < count && k < DISC_MAX; i++) {
        if (!names[i] || !cdisc_name_ok(names[i], sizeof e[0].name) || !ports[i] || !coop_addr_allowed(COOP_SCOPE_LAN, coop_addr4_class(ips[i]))) continue;
        cdisc_entry *t = &e[k++];
        t->used = 1; snprintf(t->name, sizeof t->name, "%s", names[i]);
        t->ip = t->addrs[0] = ips[i]; t->naddrs = 1; t->port = ports[i];
    }
    cplat_lock(&n->dlk);
    for (int i = 0; i < DISC_MAX; i++) was += n->disc.e[i].used;
    int same = !memcmp(n->disc.e, e, sizeof e);
    memcpy(n->disc.e, e, sizeof e);
    cplat_unlock(&n->dlk);
    if (!same) coop_logf(n, "disc: %d host(s) from the app (were %d)", k, was);
    return k;
}
// PEANUTS end
// ---------- Android/Linux: discovery is supplied by NsdManager (coop_disc_set_hosts) or direct IPv4 ----------
void cdisc_init(coop_node *n) { n->disc.impl = NULL; }
void cdisc_fini(coop_node *n) { (void)n; }
csock cdisc_fd(coop_node *n) { (void)n; return CSOCK_BAD; }
void cdisc_process(coop_node *n) { (void)n; }
void cdisc_tick(coop_node *n) {
    static int warned;
    if ((n->disc.adv_want || n->disc.browse_want) && !warned) { warned = 1; coop_logf(n, "disc: no DNS-SD on this platform: visitors join by address (DM_COOP=join:<IPv4>)"); }
}
void cdisc_stop(coop_node *n) { clear_entries(n); }
