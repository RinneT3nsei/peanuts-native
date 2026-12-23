// Peanuts Native: JNI bindings for Peanuts Local (dev.peanuts.Bridge), built into libnxlaunch.so.
#include <jni.h>
#include <stddef.h>
#include "peanuts_local.h"

#pragma weak nxhost_peanuts_local_room
#pragma weak nxhost_peanuts_local_kick
#pragma weak nxhost_peanuts_local_hosts

JNIEXPORT jstring JNICALL Java_dev_peanuts_Bridge_localRoom(JNIEnv *env, jclass cls) {
    (void)cls;
    char buf[2048] = "";
    jchar u[sizeof buf];
    if (nxhost_peanuts_local_room) nxhost_peanuts_local_room(buf, sizeof buf);
    return (*env)->NewString(env, u, (jsize)pn_local_utf16(buf, u, sizeof u / sizeof *u));
}

JNIEXPORT jint JNICALL Java_dev_peanuts_Bridge_localKick(JNIEnv *env, jclass cls, jint node) {
    (void)env; (void)cls;
    return nxhost_peanuts_local_kick ? nxhost_peanuts_local_kick(node) : -1;
}

JNIEXPORT jint JNICALL Java_dev_peanuts_Bridge_localHosts(JNIEnv *env, jclass cls, jstring spec) {
    (void)cls;
    if (!nxhost_peanuts_local_hosts || !spec) return -1;
    const char *s = (*env)->GetStringUTFChars(env, spec, NULL);
    if (!s) return -1;
    int r = nxhost_peanuts_local_hosts(s);
    (*env)->ReleaseStringUTFChars(env, spec, s);
    return r;
}
