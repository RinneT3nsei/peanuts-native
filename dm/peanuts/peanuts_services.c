// Peanuts Native (Galaxy S24 Ultra single-screen build):
// JNI accessors for live console mode (Bridge.opMode) and online state/players (Bridge.onlineState / onlinePlayers).
#if defined(__ANDROID__)
#include <jni.h>
#include <stddef.h>
#include "peanuts_frametime.h"

int dm_opmode(void);
JNIEXPORT jint JNICALL Java_dev_peanuts_Bridge_opMode(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    float last;
    return pn_ft_read(&last, 1) > 0 ? dm_opmode() : -1;
}

#pragma weak pn_online_state
size_t pn_online_state(char *out, size_t cap);
JNIEXPORT jstring JNICALL Java_dev_peanuts_Bridge_onlineState(JNIEnv *env, jclass cls) {
    (void)cls;
    char b[96] = "";
    if (pn_online_state) pn_online_state(b, sizeof b);
    return (*env)->NewStringUTF(env, b);
}

#pragma weak pn_online_players
size_t pn_online_players(char *out, size_t cap);
JNIEXPORT jstring JNICALL Java_dev_peanuts_Bridge_onlinePlayers(JNIEnv *env, jclass cls) {
    (void)cls;
    char b[1024] = "";
    if (pn_online_players) pn_online_players(b, sizeof b);
    return (*env)->NewStringUTF(env, b);
}
#endif
