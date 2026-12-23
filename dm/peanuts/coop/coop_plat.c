// Peanuts Co-op, platform layer: BSD sockets + pthreads on Android / Linux. Every socket the transport opens is non-blocking.
#include "coop_int.h"

#include <arpa/inet.h>
#include <errno.h>
#include <fcntl.h>
#include <netinet/in.h>
#include <netinet/tcp.h>
#include <poll.h>
#include <sys/socket.h>
#include <time.h>
#include <unistd.h>
static void set_nonblock(csock s) { fcntl(s, F_SETFL, fcntl(s, F_GETFL, 0) | O_NONBLOCK); }
static int would_block(void) { return errno == EAGAIN || errno == EWOULDBLOCK || errno == EINPROGRESS || errno == EINTR; }
int cplat_init(void) { return 0; }
void cplat_fini(void) {}
void cplat_mutex_init(cmutex *m) { pthread_mutex_init(m, NULL); }
void cplat_mutex_destroy(cmutex *m) { pthread_mutex_destroy(m); }
void cplat_lock(cmutex *m) { pthread_mutex_lock(m); }
void cplat_unlock(cmutex *m) { pthread_mutex_unlock(m); }
typedef struct { void (*fn)(void *); void *arg; } tramp;
static void *thread_tramp(void *p) { tramp t = *(tramp *)p; free(p); t.fn(t.arg); return NULL; }
int cplat_thread_start(cthread *t, void (*fn)(void *), void *arg) {
    tramp *p = malloc(sizeof *p); if (!p) return -1;
    p->fn = fn; p->arg = arg;
    if (pthread_create(t, NULL, thread_tramp, p)) { free(p); return -1; }
    return 0;
}
void cplat_thread_join(cthread t) { pthread_join(t, NULL); }
int64_t cplat_now_ms(void) { struct timespec ts; clock_gettime(CLOCK_MONOTONIC, &ts); return (int64_t)ts.tv_sec * 1000 + ts.tv_nsec / 1000000; }
void cplat_sleep_ns(int64_t ns) { if (ns <= 0) return; struct timespec ts = {(time_t)(ns / 1000000000), (long)(ns % 1000000000)}; while (nanosleep(&ts, &ts) && errno == EINTR) {} }
void cplat_random(void *p, size_t n) {
#if defined(__ANDROID__)
    arc4random_buf(p, n);
#else
    int fd = open("/dev/urandom", O_RDONLY); size_t got = 0;
    if (fd >= 0) { while (got < n) { ssize_t k = read(fd, (uint8_t *)p + got, n - got); if (k <= 0) break; got += (size_t)k; } close(fd); }
    uint64_t x = (uint64_t)cplat_now_ms() ^ (uint64_t)(uintptr_t)p;   // only if /dev/urandom failed
    for (; got < n; got++) { x += 0x9E3779B97F4A7C15ull; uint64_t z = x; z = (z ^ (z >> 30)) * 0xBF58476D1CE4E5B9ull; ((uint8_t *)p)[got] = (uint8_t)(z ^ (z >> 31)); }
#endif
}
void cplat_close(csock s) { if (s != CSOCK_BAD) close(s); }

static void sin_set(struct sockaddr_in *a, uint32_t ip, uint16_t port) {
    memset(a, 0, sizeof *a); a->sin_family = AF_INET; a->sin_port = htons(port); a->sin_addr.s_addr = htonl(ip);
}
static void tcp_opts(csock s) {
    int one = 1;
    setsockopt(s, IPPROTO_TCP, TCP_NODELAY, (const char *)&one, sizeof one);
#ifdef SO_NOSIGPIPE
    setsockopt(s, SOL_SOCKET, SO_NOSIGPIPE, &one, sizeof one);
#endif
    set_nonblock(s);
}
static uint16_t bound_port(csock s) { struct sockaddr_in a; socklen_t l = sizeof a; if (getsockname(s, (struct sockaddr *)&a, &l)) return 0; return ntohs(a.sin_port); }

csock cplat_udp_open(uint32_t ip, uint16_t port, uint16_t *bound) {
    csock s = socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP);
    if (s == CSOCK_BAD) return CSOCK_BAD;
    int buf = 1 << 20;
    setsockopt(s, SOL_SOCKET, SO_RCVBUF, (const char *)&buf, sizeof buf);
    setsockopt(s, SOL_SOCKET, SO_SNDBUF, (const char *)&buf, sizeof buf);
    struct sockaddr_in a; sin_set(&a, ip, port);
    if (bind(s, (struct sockaddr *)&a, sizeof a)) { cplat_close(s); return CSOCK_BAD; }
    set_nonblock(s);
    if (bound) *bound = bound_port(s);
    return s;
}
csock cplat_tcp_listen(uint32_t ip, uint16_t port, uint16_t *bound) {
    csock s = socket(AF_INET, SOCK_STREAM, IPPROTO_TCP);
    if (s == CSOCK_BAD) return CSOCK_BAD;
    int one = 1;
    setsockopt(s, SOL_SOCKET, SO_REUSEADDR, &one, sizeof one);   // a restarted host rebinds while old links sit in TIME_WAIT
    struct sockaddr_in a; sin_set(&a, ip, port);
    if (bind(s, (struct sockaddr *)&a, sizeof a) || listen(s, 8)) { cplat_close(s); return CSOCK_BAD; }
    set_nonblock(s);
    if (bound) *bound = bound_port(s);
    return s;
}
csock cplat_tcp_accept(csock l, uint32_t *ip, uint16_t *port) {
    struct sockaddr_storage a; socklen_t al = sizeof a;
    memset(&a, 0, sizeof a);
    csock s = accept(l, (struct sockaddr *)&a, &al);
    if (s == CSOCK_BAD) return CSOCK_BAD;
    tcp_opts(s);
    *ip = 0; *port = 0;
    if (a.ss_family == AF_INET) { struct sockaddr_in *v = (struct sockaddr_in *)&a; *ip = ntohl(v->sin_addr.s_addr); *port = ntohs(v->sin_port); }
    return s;
}
csock cplat_tcp_connect(uint32_t ip, uint16_t port) {
    csock s = socket(AF_INET, SOCK_STREAM, IPPROTO_TCP);
    if (s == CSOCK_BAD) return CSOCK_BAD;
    tcp_opts(s);
    struct sockaddr_in a; sin_set(&a, ip, port);
    if (connect(s, (struct sockaddr *)&a, sizeof a) && !would_block()) { cplat_close(s); return CSOCK_BAD; }
    return s;
}
int cplat_tcp_connected(csock s) {
    int e = 0; socklen_t l = sizeof e;
    if (getsockopt(s, SOL_SOCKET, SO_ERROR, (char *)&e, &l) || e) return -1;
    return 1;
}
int64_t cplat_send(csock s, const void *p, size_t n) {
    ssize_t k = send(s, p, n, MSG_NOSIGNAL);
    if (k >= 0) return (int64_t)k;
    return would_block() ? -1 : -2;
}
int64_t cplat_recv(csock s, void *p, size_t n) {
    ssize_t k = recv(s, p, n, 0);
    if (k >= 0) return (int64_t)k;
    return would_block() ? -1 : -2;
}
int cplat_sendto(csock s, const void *p, size_t n, uint32_t ip, uint16_t port) {
    struct sockaddr_in a; sin_set(&a, ip, port);
    ssize_t k = sendto(s, p, n, 0, (struct sockaddr *)&a, sizeof a);
    return k >= 0 || would_block() ? 0 : -2;
}
int64_t cplat_recvfrom(csock s, void *p, size_t n, uint32_t *ip, uint16_t *port) {
    struct sockaddr_in a; socklen_t l = sizeof a;
    memset(&a, 0, sizeof a);
    ssize_t k = recvfrom(s, p, n, 0, (struct sockaddr *)&a, &l);
    if (k < 0) return would_block() ? -1 : errno == ECONNREFUSED ? -3 : -2;
    if (a.sin_family != AF_INET) return -3;
    *ip = ntohl(a.sin_addr.s_addr); *port = ntohs(a.sin_port);
    return (int64_t)k;
}
#include <ifaddrs.h>
#include <net/if.h>
int cplat_local_addrs(caddr *out, int max, int profiles) {
    struct ifaddrs *ifs = NULL; int k = 0;
    (void)profiles;
    if (getifaddrs(&ifs)) return -1;
    for (struct ifaddrs *i = ifs; i && k < max; i = i->ifa_next) {
        if (!i->ifa_addr || i->ifa_addr->sa_family != AF_INET || (i->ifa_flags & (IFF_UP | IFF_RUNNING)) != (IFF_UP | IFF_RUNNING) || (i->ifa_flags & IFF_LOOPBACK)) continue;
        out[k].ip = ntohl(((const struct sockaddr_in *)(const void *)i->ifa_addr)->sin_addr.s_addr);
        out[k].mask = i->ifa_netmask ? ntohl(((const struct sockaddr_in *)(const void *)i->ifa_netmask)->sin_addr.s_addr) : 0;
        out[k].is_public = 0; k++;
    }
    freeifaddrs(ifs);
    return k;
}
int cplat_route_ip(uint32_t *ip) {   // connect() on a UDP socket picks the source address and sends nothing
    static const uint32_t to[2] = {0x08080808u, 0xE00000FBu};   // a public address (the default route), else the mDNS group 224.0.0.251
    for (int i = 0; i < 2; i++) {
        csock s = socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP);
        if (s == CSOCK_BAD) return -1;
        struct sockaddr_in a, b; socklen_t l = sizeof b; sin_set(&a, to[i], i ? 5353 : 53);
        int ok = !connect(s, (struct sockaddr *)&a, sizeof a) && !getsockname(s, (struct sockaddr *)&b, &l) && b.sin_addr.s_addr != 0;
        cplat_close(s);
        if (ok) { *ip = ntohl(b.sin_addr.s_addr); return 0; }
    }
    return -1;
}
int cplat_poll(cpollfd *f, int n, int ms) {
    struct pollfd p[64]; if (n > 64) n = 64;
    for (int i = 0; i < n; i++) {
        p[i].fd = f[i].s; p[i].revents = 0; f[i].got = 0;
        p[i].events = (short)((f[i].want & CP_IN ? POLLIN : 0) | (f[i].want & CP_OUT ? POLLOUT : 0));
    }
    int k = poll(p, (nfds_t)n, ms);
    if (k < 0) return errno == EINTR ? 0 : -1;
    for (int i = 0; i < n; i++) {
        if (p[i].revents & (POLLIN | POLLHUP)) f[i].got |= CP_IN;   // a hang-up reads as end of stream
        if (p[i].revents & POLLOUT) f[i].got |= CP_OUT;
        if (p[i].revents & (POLLERR | POLLNVAL)) f[i].got |= CP_ERR;
    }
    return k;
}
