// Coin pusher : pont JNI vers le cœur de simulation (coinpusher_core.h, Jolt Physics).

#include "coinpusher_core.h"
#include <jni.h>

namespace {
cp::World *world(jlong h) { return reinterpret_cast<cp::World *>(h); }
}

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_Atom2Universe_app_games_coinpusher_CoinPusherNative_create(
        JNIEnv *env, jclass, jfloatArray boxesArr, jfloatArray pushersArr, jfloatArray paramsArr) {
    jfloat *b = env->GetFloatArrayElements(boxesArr, nullptr);
    jfloat *p = env->GetFloatArrayElements(pushersArr, nullptr);
    jfloat *params = env->GetFloatArrayElements(paramsArr, nullptr);
    float prm[7] = {0, 0, 0, 0, 0, 0, 0};
    jsize np = std::min<jsize>(7, env->GetArrayLength(paramsArr));
    for (jsize i = 0; i < np; ++i) prm[i] = params[i];
    auto *w = new cp::World(b, env->GetArrayLength(boxesArr) / 7, p, env->GetArrayLength(pushersArr) / 14,
                            prm, cp::Tuning());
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

JNIEXPORT void JNICALL
Java_com_Atom2Universe_app_games_coinpusher_CoinPusherNative_step(JNIEnv *, jclass, jlong h, jfloat dt) {
    world(h)->step(dt);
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
Java_com_Atom2Universe_app_games_coinpusher_CoinPusherNative_activeCount(JNIEnv *, jclass, jlong h) {
    return (jint) world(h)->system.GetNumActiveBodies(JPH::EBodyType::RigidBody);
}

} // extern "C"
