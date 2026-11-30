// Renvoie la clé de déchiffrement des images de l'APK (voir util/SecureAssets.kt).
//
// La clé n'apparaît nulle part en clair : l'en-tête assetkey_generated.h (écrit au build depuis local.properties,
// ignoré par git) ne contient que des octets masqués, et c'est ici, à l'exécution, qu'ils sont remis en clair.
// Sans clé (copie du dépôt), A2U_HAS_KEY vaut 0 et la fonction renvoie une chaîne vide : les images, chiffrées par
// git-crypt, sont de toute façon absentes et les jeux concernés se cachent.

#include <jni.h>
#include "assetkey_generated.h"

extern "C" JNIEXPORT jstring JNICALL
Java_com_Atom2Universe_app_util_SecureAssets_nativeKey(JNIEnv* env, jobject /*thiz*/) {
#if A2U_HAS_KEY
    static const char* H = "0123456789abcdef";
    char hex[33];
    for (int i = 0; i < 16; ++i) {
        unsigned char b = (unsigned char)(A2U_ENC[i] ^ (unsigned char)(0x5A + i * 31));
        hex[i * 2] = H[(b >> 4) & 0xF];
        hex[i * 2 + 1] = H[b & 0xF];
    }
    hex[32] = '\0';
    return env->NewStringUTF(hex);
#else
    return env->NewStringUTF("");
#endif
}
