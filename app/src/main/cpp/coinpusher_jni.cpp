// Coin pusher : pont JNI vers le cœur de simulation (coinpusher_core.h, Jolt Physics).

#include "coinpusher_core.h"
#include <jni.h>

namespace {
cp::World *world(jlong h) { return reinterpret_cast<cp::World *>(h); }
}

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_Atom2Universe_app_games_coinpusher_CoinPusherNative_create(
        JNIEnv *env, jclass, jfloatArray boxesArr, jfloatArray pushersArr, jfloatArray paramsArr,
        jfloatArray boardArr) {
    jfloat *b = env->GetFloatArrayElements(boxesArr, nullptr);
    jfloat *p = env->GetFloatArrayElements(pushersArr, nullptr);
    jfloat *params = env->GetFloatArrayElements(paramsArr, nullptr);
    // params : les 7 du monde, puis longueur et angle du rebord des pousseurs, rayon et épaisseur des jetons,
    // réglage tout fait (cp::applyPreset).
    float prm[12] = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0};
    jsize np = std::min<jsize>(12, env->GetArrayLength(paramsArr));
    for (jsize i = 0; i < np; ++i) prm[i] = params[i];
    cp::Tuning tuning;
    tuning.lipLength = prm[7];
    tuning.lipAngle = prm[8];
    jfloat *bd = env->GetFloatArrayElements(boardArr, nullptr);
    bool hasBoard = env->GetArrayLength(boardArr) >= 7;
    auto *w = new cp::World(b, env->GetArrayLength(boxesArr) / cp::BOX_STRIDE, p, env->GetArrayLength(pushersArr) / 14,
                            prm, tuning, hasBoard ? bd : nullptr);
    env->ReleaseFloatArrayElements(boardArr, bd, JNI_ABORT);
    env->ReleaseFloatArrayElements(boxesArr, b, JNI_ABORT);
    env->ReleaseFloatArrayElements(pushersArr, p, JNI_ABORT);
    env->ReleaseFloatArrayElements(paramsArr, params, JNI_ABORT);
    return reinterpret_cast<jlong>(w);
}

JNIEXPORT void JNICALL
Java_com_Atom2Universe_app_games_coinpusher_CoinPusherNative_destroy(JNIEnv *, jclass, jlong h) {
    delete world(h);
}

JNIEXPORT jint JNICALL
Java_com_Atom2Universe_app_games_coinpusher_CoinPusherNative_addCoin(
        JNIEnv *, jclass, jlong h, jfloat x, jfloat y, jfloat z,
        jfloat qx, jfloat qy, jfloat qz, jfloat qw,
        jfloat vx, jfloat vy, jfloat vz, jint type, jboolean awake) {
    return world(h)->addCoin(x, y, z, qx, qy, qz, qw, vx, vy, vz, type, awake);
}

JNIEXPORT jint JNICALL
Java_com_Atom2Universe_app_games_coinpusher_CoinPusherNative_addTower(
        JNIEnv *, jclass, jlong h, jfloat x, jfloat y0, jfloat z, jint n, jint type) {
    return world(h)->addTower(x, y0, z, n, type);
}

JNIEXPORT jint JNICALL
Java_com_Atom2Universe_app_games_coinpusher_CoinPusherNative_addItem(
        JNIEnv *, jclass, jlong h, jint kind, jfloat x, jfloat y, jfloat z,
        jfloat qx, jfloat qy, jfloat qz, jfloat qw, jfloat vx, jfloat vy, jfloat vz, jboolean awake) {
    return world(h)->addItem(kind, x, y, z, qx, qy, qz, qw, vx, vy, vz, awake);
}

JNIEXPORT void JNICALL
Java_com_Atom2Universe_app_games_coinpusher_CoinPusherNative_step(JNIEnv *, jclass, jlong h, jfloat dt) {
    world(h)->step(dt);
}

JNIEXPORT jint JNICALL
Java_com_Atom2Universe_app_games_coinpusher_CoinPusherNative_settle(JNIEnv *, jclass, jlong h, jfloat dt, jint maxSteps) {
    return world(h)->settle(dt, maxSteps);
}

JNIEXPORT jint JNICALL
Java_com_Atom2Universe_app_games_coinpusher_CoinPusherNative_read(
        JNIEnv *env, jclass, jlong h, jobject buffer, jintArray wonTypesArr) {
    auto *out = static_cast<float *>(env->GetDirectBufferAddress(buffer));
    jlong cap = env->GetDirectBufferCapacity(buffer);
    jsize typeCap = env->GetArrayLength(wonTypesArr);
    std::vector<int> types((size_t) typeCap);
    int nTypes = 0;
    int n = world(h)->read(out, (size_t) cap, types.data(), typeCap, &nTypes);
    if (nTypes > 0) {
        std::vector<jint> tmp(types.begin(), types.begin() + nTypes);
        env->SetIntArrayRegion(wonTypesArr, 0, nTypes, tmp.data());
    }
    return n;
}

JNIEXPORT jint JNICALL
Java_com_Atom2Universe_app_games_coinpusher_CoinPusherNative_readPrev(JNIEnv *env, jclass, jlong h, jobject buffer) {
    auto *out = static_cast<float *>(env->GetDirectBufferAddress(buffer));
    jlong cap = env->GetDirectBufferCapacity(buffer);
    return world(h)->readPrev(out, (size_t) cap);
}

JNIEXPORT jint JNICALL
Java_com_Atom2Universe_app_games_coinpusher_CoinPusherNative_activeCount(JNIEnv *, jclass, jlong h) {
    return (jint) world(h)->freeActiveCount();
}

JNIEXPORT jint JNICALL
Java_com_Atom2Universe_app_games_coinpusher_CoinPusherNative_carriedCount(JNIEnv *, jclass, jlong h) {
    return (jint) world(h)->carriedCount();
}

/** Détail du temps par phase depuis la dernière lecture (9 nombres, voir World::phaseMs) ; remis à zéro. */
JNIEXPORT void JNICALL
Java_com_Atom2Universe_app_games_coinpusher_CoinPusherNative_profile(JNIEnv *env, jclass, jlong h, jfloatArray out) {
    cp::World *w = world(h);
    jfloat tmp[9];
    for (int i = 0; i < 9; ++i) { tmp[i] = (jfloat) w->phaseMs[i]; w->phaseMs[i] = 0; }
    env->SetFloatArrayRegion(out, 0, 9, tmp);
}

} // extern "C"
