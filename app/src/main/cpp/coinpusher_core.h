// Coin pusher : simulation 3D des pièces avec Jolt Physics (licence MIT, voir jolt/LICENSE).
// Cœur sans JNI : utilisé par coinpusher_jni.cpp (appli) et coinpusher_bench.cpp (banc sur tablette).
#pragma once

#include <array>
#include <Jolt/Jolt.h>
#include <Jolt/RegisterTypes.h>
#include <Jolt/Core/Factory.h>
#include <Jolt/Core/TempAllocator.h>
#include <Jolt/Core/JobSystemThreadPool.h>
#include <Jolt/Physics/PhysicsSettings.h>
#include <Jolt/Physics/PhysicsSystem.h>
#include <Jolt/Physics/Collision/Shape/BoxShape.h>
#include <Jolt/Physics/Collision/Shape/CylinderShape.h>
#include <Jolt/Physics/Collision/Shape/ConvexHullShape.h>
#include <Jolt/Physics/Collision/Shape/StaticCompoundShape.h>
#include <Jolt/Physics/Collision/Shape/RotatedTranslatedShape.h>
#include <Jolt/Physics/Body/BodyCreationSettings.h>

#include <cmath>
#include <mutex>
#include <vector>
#include <thread>
#include <algorithm>
#include <chrono>
#include <fstream>
#include <string>
#if defined(__linux__)
#include <sched.h>
#endif

namespace cp {

using namespace JPH;

/** Réglages de la physique des pièces (valeurs retenues par défaut). */
struct Tuning {
    // Réglage retenu le 01/12 au banc (coinpusher_bench, réglage « G4 ») :
    // - prisme à 16 côtés : le cylindre Jolt ne s'endort jamais en tas et tremble ;
    // - sommeil pièce par pièce : sans lui, tout le tas forme un seul groupe, toujours éveillé ;
    // - peu de passes (2) mais 3 sous-pas : la poussée reste locale au lieu de bouger le tas en bloc,
    //   les pièces figées tiennent les piles.
    float coinFriction = 0.55f;
    float coinRestitution = 0.0f;
    float staticRestitution = 0.0f;
    float linearDamping = 0.3f;
    float angularDamping = 0.9f;
    float slop = 0.01f;
    float speculative = 0.02f;
    float sleepVelocity = 0.15f;
    float sleepTime = 0.25f;
    int velocitySteps = 6;
    int positionSteps = 2;
    int hullSides = 16;         // 0 = cylindre Jolt, sinon prisme à N côtés
    float convexRadius = 0.03f;
    float baumgarte = 0.2f;
    float coinDensity = 1000.0f;
    // 12 sous-pas, 6 passes (banc du 01/12, test « towers ») : de vraies piles de 20 à 30 pièces séparées
    // tiennent debout et glissent en bloc quand le pousseur frotte leur base ; à 3 sous-pas elles s'enfoncent et s'écroulent.
    // 03/12 : physique à 60 pas/s (CoinPusherSim.STEP) au lieu de 120, 6 sous-pas au lieu de 12. Banc (table 1 étage,
    // partie de 276 pièces) : calcul −61 % (177 au lieu de 454 ms par seconde de jeu), 1,5 fois plus de petits sauts,
    // 113 pièces gagnées au lieu de 157. 60 × 12 : −30 % ; 60 × 8 : −49 % (plus de sauts) ; amortisseur plus doux
    // (baumgarte 0,1 ou 0,05) : rien de mesurable.
    // 04/12 : 4 sous-pas au lieu de 6 (banc PC, table 1 étage, 60 pas/s) : −35 % de calcul (62 au lieu de 95 ms par seconde
    // de jeu), moins de sauts (78 au lieu de 133 sur le plateau), 235 pièces gagnées au lieu de 206 ; tours de 12 et 20 tenues.
    // 3 sous-pas : −39 % seulement, tours qui se tassent (hauteur 3,69 au lieu de 3,75) et jeu plus dur (148 gagnées).
    // 45 ou 30 pas/s : plus de pièces éveillées (l'écart se mange) et la table se remplit : pas retenu.
    int collisionSteps = 4;
    float inertiaMultiplier = 3.0f;
    // Sommeil pièce par pièce : une pièce immobile est figée (cinématique, hors des groupes de Jolt) ;
    // elle se réveille si une pièce qui bouge la touche, ou si le pousseur s'approche.
    bool perCoinFreeze = true;
    float freezeVelocity = 0.15f;   // u/s
    float freezeAngular = 0.8f;     // rad/s
    float freezeTime = 0.2f;        // s
    // Vitesse d'approche (le long du contact) qui réveille une pièce figée. 0,3 avant le 04/12, mais le contact voyait
    // alors un sous-pas de pesanteur en plus (voir FreezeListener::check) : en vrai presque tout contact réveillait.
    // Banc « game » 30 s (gagnées / éjections / sauts / ms par pas), ancien → corrigé à 0,3 → corrigé à 0,08 :
    // table 1 : 235/256/56/0,98 → 39/885/160/0,84 → 191/308/60/0,80 ; Tours : 133/386/45/0,74 → 26/386/45/0,61 →
    // 163/437/30/0,57 ; Casino 1 : 48/943/193/3,34 → 38/757/99/1,69 → 90/499/91/1,98 (60 s : 245/1340/303/3,91
    // → 232/759/157/2,86).
    float wakeApproach = 0.08f;
    float wakeSpeedBelow = 0.06f;   // pièce figée posée sur une pièce qui bouge : réveil dès cette vitesse
    // Pièces sur la tranche : un prisme tient debout sur une de ses faces, une vraie pièce rarement.
    float wakePenetration = 0.12f;  // une pièce qui s'enfonce de plus que ça dans une pièce figée la réveille (avant qu'elle soit éjectée)
    float freezeMaxTilt = 90.0f;    // degrés : au-delà, une pièce n'est jamais figée
    float tipAccel = 0.0f;          // rad/s² qui couchent une pièce lente trop penchée (0 = rien)
    float tipFromTilt = 55.0f;      // degrés à partir desquels on la couche
    // Pousseur : part de mouvement « en triangle » (demi-tour sec = léger à-coup) mêlée au mouvement doux.
    float pusherJerk = 0.8f;
    // Coup sec à chaque bout de course : le pousseur dépasse de knockAmp puis revient en knockTime s
    // (assez fort pour coucher une pièce debout posée dessus).
    float knockAmp = 0.14f;
    float knockTime = 0.07f;
    // Rebord à l'avant du dessus du pousseur : plaque inclinée qui monte vers le bord (0 = pas de rebord).
    float lipLength = 0.0f;
    float lipAngle = 0.0f;          // radians
    // Garde-fou d'énergie : aucune pièce ne monte plus vite que ça ni ne file plus vite à l'horizontale (u/s).
    float maxUpSpeed = 4.0f;
    float maxSideSpeed = 12.0f;
    bool rescue = true;             // filet : pièce passée dans un pousseur remise dessus
    int jobThreads = 0;             // fils de calcul de Jolt (0 = 3, ou moins si peu de cœurs)
    // Réglages de Jolt prévus pour des mètres ; notre monde est ~50 fois plus petit pour lui (1 unité ≈ 2 cm).
    // 0 = valeur de Jolt. pairCacheDist : déplacement relatif sous lequel un contact est réutilisé tel quel ;
    // preserveDist : point de contact qui a moins bougé que ça garde son impulsion (démarrage à chaud).
    // Banc du 01/12 (load, 3 étages) : 0,05 / 0,1 divise par 2 les pointes de calcul au départ réel (pire pas
    // 6,6 ms au lieu de 12,7) et tient les tours de 20 et 30 ; à 1 000 pièces, −10 % seulement.
    float pairCacheDist = 0.05f;
    float preserveDist = 0.1f;
    // Tranche glissante (03/12) : rimFriction = frottement pièce contre pièce quand le contact est sur la tranche
    // (normale à moins de rimNormalY de l'horizontale ; < 0 = frottement normal) ; face contre face : inchangé.
    // rimBevel : dessus et dessous en retrait de rimBevel × demi-épaisseur (tranche en biseau, 0 = droite).
    // Banc « game » sur la table 1 étage, 276 pièces lâchées en 2 min 18 : tranche droite accrocheuse = tout ressort
    // (282 gagnées, tas qui fond à 216) ; glissante seule = 209 gagnées, tas stable vers 290 (3,6 ms/pas au plus) ;
    // le moindre biseau (0,15 à 0,7) = les pièces montent en mur devant le pousseur, le tas grossit sans fin
    // (350 à 490 pièces, 0 à 155 gagnées), deux fois plus de pièces éjectées et un calcul qui s'alourdit.
    float rimBevel = 0.0f;
    float rimFriction = 0.12f;
    float rimNormalY = 0.75f;
    // Tranche glissante seulement quand ça bouge : sous rimStaticSpeed u/s de vitesse relative, frottement normal
    // (une pièce penchée sur une autre tient au lieu de glisser lentement sans jamais se figer). 0 = toujours glissante.
    // Banc game 1 étage, tas en vrac (03/12) : 0,6 = −9 % de calcul, moins de sauts, mais plus de pièces gagnées que
    // lâchées (le tas fond : jeu plus facile) ; 0,3 = rien. Gel à 0,25 u/s au lieu de 0,15 : rien.
    float rimStaticSpeed = 0.0f;
    // Pièces portées (03/12, son idée) : une pièce posée sur un pousseur, immobile par rapport à lui, est figée et
    // simplement déplacée avec lui pendant la course ; elle redevient libre autour de chaque demi-tour (à-coup et
    // coup sec : c'est là que les pièces glissent sur le dessus), près du mur racleur, près du bord avant,
    // ou dès qu'une pièce libre la bouscule. Fenêtre libre : carryBefore s avant chaque demi-tour, carryAfter s
    // après (coup sec compris) ; carryRest : temps immobile (par rapport au pousseur) avant d'être portée.
    bool carry = true;
    float carryBefore = 0.03f;
    float carryAfter = 0.12f;
    float carryRest = 0.1f;
    // Mur racleur : il ne touche les pièces que quand le pousseur recule ; une pièce portée redevient libre
    // quand elle sera à moins de carryWallMargin (en plus du rayon) du mur dans carryLookahead s.
    // Banc du 03/12 (3 étages) : avec une marge fixe de 0,4 et sans le rebord, seules 40 des 144 pièces libres
    // posées sur un dessus pouvaient être portées.
    float carryWallMargin = 0.05f;
    float carryLookahead = 0.12f;
    float carryEdgeMargin = 0.05f;  // la pièce ne dépasse pas du bord avant (rebord compris)
    float carryMaxHeight = 2.0f;    // hauteur au-dessus du dessus du pousseur jusqu'où on porte (piles)
    // Au recul, le mur retient la première rangée ; portées (masse infinie), les pièces de derrière l'écrasaient
    // contre lui et la grappe explosait (pièces qui sautent, vu en jeu le 03/12). carryRetreat = false : on ne
    // porte que pendant l'avancée. carryReleaseAbove : une pièce portée libérée libère aussi celles posées dessus
    // (sinon elle est prise en étau entre le dessus du pousseur et la pile figée au-dessus d'elle).
    // Banc « game » du 03/12, sauts sur un dessus (pas qui monte de plus de 0,04 ou glisse de plus de 0,15) :
    // 1 étage 216 portées aussi au recul, 18 avancée seule, 26 sans porter ; calcul −12 % par rapport à sans porter
    // (−24 % en portant aussi au recul). 3 étages : 468 / 269 / 290, calcul −11 %.
    bool carryRetreat = false;
    bool carryReleaseAbove = true;
    bool wakeGravityStep = true;   // banc : false = ancien réveil (vitesse vue avec un sous-pas de pesanteur)
    // Piles (03/12, table Tours) : une pièce qui se réveille réveille aussi, d'un coup, les pièces figées posées sur
    // elle, puis celles posées sur celles-ci, etc. Même raison que carryReleaseAbove : sans ça, la pièce du bas d'une
    // tour bougeait sous une pile figée (masse infinie) et la tour tremblait, ses pièces se réveillant une à une.
    bool wakeAbove = true;
    // Piles rigides : dans un contact face contre face entre deux pièces, le solveur compte celle du dessous comme
    // plus lourde (inverse de masse × stackMassScale), comme si elle portait tout ce qui est au-dessus. Avec peu de
    // passes, le poids d'une haute pile ne descend pas jusqu'en bas en un pas : la pile s'enfonce, rebondit, plie
    // (gelée). Ici chaque pièce tient sur celle du dessous et la suit. 1 = rien. Normale à moins de
    // acos(stackNormalY) de la verticale = face contre face.
    float stackMassScale = 0.25f;
    float stackNormalY = 0.8f;
    // Seulement entre pièces alignées comme dans une pile (centres à moins de stackMaxOffset rayons à l'horizontale) ;
    // pas dans le tas en vrac, où des pièces se chevauchent à moitié.
    float stackMaxOffset = 0.5f;
    // Réveil avant le choc : une pièce libre qui file vers une pièce figée la réveille avant le pas, pas après. Sinon,
    // pendant ce pas, la figée est un mur (masse infinie) : la pièce lancée s'arrête net et ne transmet rien
    // (banc towers du 03/12 : tour cognée au pied ou au milieu à 3 u/s, rien ne bougeait).
    bool wakeAhead = true;
    // Banc game du 03/12 (partie de 276 pièces lâchées, à 60 pas/s) avec ces trois réglages, contre sans aucun :
    // 1 étage : 118 sauts au lieu de 369, 330 pièces éjectées au lieu de 700, 184 gagnées au lieu de 113, calcul +3 %.
    // Tours : 154 gagnées au lieu de 30 ; piles rigides partout (même dans le tas) = 2 fois plus de sauts sur le plateau.
    // Banc towers (piles de 12 pièces et 20 jetons) : tremblement 10 à 50 fois plus faible, plus d'affaissement.
    // Essayé et retiré (03/12, son idée « poussée qui s'essouffle ») : une pièce figée loin dans la chaîne de poussée
    // ne se réveillait qu'avec une chance par rang (60 %, 40 %, 25 %). Banc game 1 étage, tas en vrac : plus aucune
    // pièce gagnée (la poussée ne traverse jamais les ~10 pièces jusqu'au bord), tas de 434 à 710 pièces, 5 fois plus
    // de pièces écrasées et de sauts, calcul inchangé. Même leçon que le biseau : le tas doit avancer d'un bloc.

    // Matières par sorte (04/12, d'après Coin Pusher Casino) : jetons à part des pièces (< 0 = comme les pièces).
    float chipFriction = -1.0f;
    float chipRestitution = -1.0f;
    // Pièce (pas jeton) : frottement du contact = le plus petit des deux (« Minimum » d'Unity Physics) au lieu de la
    // moyenne géométrique de Jolt : une pièce reste glissante sur tout, même sur un bord accrocheur.
    bool coinFrictionMin = false;
    // Vitesse d'approche sous laquelle un choc ne rebondit pas (0 = valeur de Jolt, 1 u/s : trop bas pour notre échelle).
    float minRestitutionSpeed = 0.0f;
    // Bord avant accrocheur (« Coin_Ledge ») : sur les ledgeDepth derniers u du plateau du bas, le sol frotte ledgeFriction.
    float ledgeDepth = 0.0f;
    float ledgeFriction = 0.0f;
};

/**
 * Réglages tout faits, choisis par machine (params[11]).
 * 1 = Coin Pusher Casino (jeu Steam, Unity DOTS + Havok), lu dans ses fichiers le 04/12 et mis à notre échelle (leurs
 * jetons font 0,3 de rayon, les nôtres 1,2 : ×4) : jetons frottement 0,2 et rebond 0,7 ; pièces 0,217 au plus petit ;
 * aucun amortissement ; inertie calculée (pas ×3) ; bord avant 0,956 ; pas de tranche glissante à part.
 * La pesanteur (25 chez eux, 100 chez nous) et le frottement du sol et du pousseur (0,2) viennent de la machine (Kotlin).
 * Banc PC « game 30 » sur la table casino (276 pièces lâchées ; gagnées / éjections / sauts / ms par pas) :
 *   avant 33 / 1000 / 102 / 2,88 ; tout comme eux (pièces 0,3 et jetons 0,7 de rebond dès 4 u/s) 61 / 1088 / 214 / 3,34 ;
 *   sans aucun rebond 66 / 811 / 122 / 2,84 ; rebond des jetons seuls, dès 8 u/s (retenu) 48 / 943 / 193 / 2,93.
 *   Le rebond des pièces fait sauter les pièces posées sur le pousseur au coup sec des bouts et coûte +17 %.
 *   Pesanteur 200 : 79 / 1096 / 97 / 3,41 ; 390 : 77 / 1854 / 261 / 3,38. Avec notre amortissement : 17 gagnées, +30 %.
 *   Même calcul relancé : mêmes chiffres (à 1 % près pour le temps).
 */
inline void applyPreset(Tuning &t, int preset) {
    if (preset != 1) return;
    t.coinFriction = 0.217f;
    t.coinFrictionMin = true;
    t.coinRestitution = 0.0f;
    t.chipFriction = 0.2f;
    t.chipRestitution = 0.7f;
    t.linearDamping = 0.0f;
    t.angularDamping = 0.0f;
    t.inertiaMultiplier = 1.0f;
    t.rimFriction = -1.0f;
    t.minRestitutionSpeed = 8.0f;
    t.ledgeDepth = 1.5f;
    t.ledgeFriction = 0.956f;
}

namespace Layers {
    constexpr ObjectLayer STATIC = 0;
    constexpr ObjectLayer MOVING = 1;
}
namespace BPLayers {
    constexpr BroadPhaseLayer STATIC(0);
    constexpr BroadPhaseLayer MOVING(1);
}

class LayerPairs final : public ObjectLayerPairFilter {
public:
    bool ShouldCollide(ObjectLayer a, ObjectLayer b) const override { return a == Layers::MOVING || b == Layers::MOVING; }
};
class BPInterface final : public BroadPhaseLayerInterface {
public:
    uint GetNumBroadPhaseLayers() const override { return 2; }
    BroadPhaseLayer GetBroadPhaseLayer(ObjectLayer l) const override { return l == Layers::STATIC ? BPLayers::STATIC : BPLayers::MOVING; }
#if defined(JPH_EXTERNAL_PROFILE) || defined(JPH_PROFILE_ENABLED)
    const char *GetBroadPhaseLayerName(BroadPhaseLayer l) const override { return l == BPLayers::STATIC ? "STATIC" : "MOVING"; }
#endif
};
class ObjVsBP final : public ObjectVsBroadPhaseLayerFilter {
public:
    bool ShouldCollide(ObjectLayer l, BroadPhaseLayer bp) const override { return l == Layers::MOVING || bp == BPLayers::MOVING; }
};

inline void initJolt() {
    static std::once_flag once;
    std::call_once(once, [] {
        RegisterDefaultAllocator();
        Factory::sInstance = new Factory();
        RegisterTypes();
    });
}

/**
 * Garde le fil appelant sur les gros cœurs (fréquence max au moins 70 % de la plus haute).
 * Les fils de Jolt s'attendent à chaque sous-pas : un seul d'entre eux sur un petit cœur lent ralentit tout le pas.
 */
inline void pinToBigCores() {
#if defined(__linux__)
    static cpu_set_t set;
    static bool ready = false;
    static std::once_flag once;
    std::call_once(once, [] {
        unsigned n = std::max(1u, std::thread::hardware_concurrency());
        std::vector<long> freq(n, 0);
        long best = 0;
        for (unsigned i = 0; i < n; ++i) {
            std::ifstream in("/sys/devices/system/cpu/cpu" + std::to_string(i) + "/cpufreq/cpuinfo_max_freq");
            if (in >> freq[i]) best = std::max(best, freq[i]);
        }
        CPU_ZERO(&set);
        int count = 0;
        for (unsigned i = 0; i < n; ++i) if (best > 0 && freq[i] * 10 >= best * 7) { CPU_SET(i, &set); count++; }
        ready = count >= 2;
    });
    if (ready) sched_setaffinity(0, sizeof(set), &set);
#endif
}

struct Pusher {
    BodyID id;
    Vec3 base, axis;
    float stroke, period, phase, spin;
    Vec3 offset = Vec3::sZero();
    float angle = 0;
    Vec3 half = Vec3::sZero();      // demi-tailles de la plaque (sans le rebord)
    Vec3 vel = Vec3::sZero();       // vitesse du dernier pas (pièces portées)
    Vec3 delta = Vec3::sZero();     // déplacement du dernier pas
    float wallZ = -1e9f;            // face avant du mur qui racle le dessus (-1e9 = pas de mur)
    Vec3 prevPos = Vec3::sZero();   // position et angle avant le dernier pas (dessin lissé entre deux pas)
    float prevAngle = 0;
    Vec3 cc = Vec3::sZero();        // centre du corps Jolt et demi-étendue de sa forme, relus deux fois par pas (nearPusher)
    Vec3 he = Vec3::sZero();
};

/** exited : déjà sortie de la planche par le bas (comptée une seule fois pour la fente bonus). */
/** carrier : pousseur qui porte la pièce figée (-1 = pas portée). */
/** prevP, prevQ : pose avant le dernier pas (le dessin passe en douceur de l'une à l'autre). */
struct Coin { BodyID id; int type; float rest = 0; bool inBoard = false; float stuck = 0; bool exited = false; int carrier = -1;
              Vec3 prevP = Vec3::sZero(); Quat prevQ = Quat::sIdentity(); };

/** Planche vitrée : zone (boîte) où les pièces ne s'endorment jamais (pesanteur réglable). */
struct Board {
    bool on = false;
    float x0 = 0, x1 = 0, y0 = 0, y1 = 0, z0 = 0, z1 = 0, gravityFactor = 1;
    bool contains(RVec3Arg p) const {
        return on && p.GetX() > x0 && p.GetX() < x1 && p.GetY() > y0 && p.GetY() < y1 && p.GetZ() > z0 && p.GetZ() < z1;
    }
};

constexpr uint64 COIN_FLAG = 1ull << 32;
/** Boîte fixe : centre, demi-tailles, frottement, lacet (autour de Y) et roulis (autour de son axe Z). */
// Boîte fixe : cx, cy, cz, hx, hy, hz, frottement, yaw, roll, forme (0 boîte ; 1 plot rond debout : rayon hx,
// demi-hauteur hy ; 2 bosse couchée en travers : cylindre le long de X, demi-longueur hx, rayon hy).
constexpr int BOX_STRIDE = 10;
constexpr size_t MAX_COINS = 6000;
constexpr size_t MAX_ITEMS = 8;
/** Sorties de la planche gardées entre deux lectures (fente bonus). */
constexpr size_t MAX_EXITS = 16;

/**
 * Jeton (pièce de type CHIP_TYPE) : même physique qu'une pièce, en plus large et plus épais
 * (mêmes rapports que CoinDims.CHIP_* côté Kotlin et le shader des pièces).
 */
constexpr int CHIP_TYPE = 3;
/** Types 3 à 7 : jetons de couleurs différentes (même physique) ; les gros objets ont des types à part (100 et plus). */
constexpr int CHIP_TYPE_LAST = 7;
inline bool isChip(int type) { return type >= CHIP_TYPE && type <= CHIP_TYPE_LAST; }
/** Taille des jetons par rapport aux pièces : propre à chaque machine (params 9 et 10 ; 1,2 et 1,25 si absents). */
inline float CHIP_RADIUS_SCALE = 1.2f;
inline float CHIP_HEIGHT_SCALE = 1.25f;

/**
 * Gros objets posés sur le plateau (mêmes tailles que CoinPusherItems.kt, qui les dessine) :
 * 0 lingot d'or, 1 rouleau de billets, 2 jeton de casino, 3 clé de voiture, 4 tabouret.
 */
struct Item { BodyID id; int kind; Vec3 prevP = Vec3::sZero(); Quat prevQ = Quat::sIdentity(); };

/** Sorte du tabouret (CpItemKind.STOOL) : fixé au sol, jamais poussé. */
constexpr int STOOL_KIND = 4;

/** Échelle des objets (même valeur que CpItemKind.SCALE) : tailles ci-dessous × ITEM_SCALE. */
constexpr float ITEM_SCALE = 2.0f;

inline RefConst<Shape> itemShape(int kind) {
    const float k = ITEM_SCALE;
    // Densité proche de celle des pièces : un objet beaucoup plus lourd écrase et éjecte les pièces dessous.
    switch (kind) {
    case 0: {   // lingot : tronc de pyramide, dessous 1,7 × 0,84, dessus 1,36 × 0,56, haut 0,42
        Array<Vec3> pts;
        for (int sx : {-1, 1}) for (int sz : {-1, 1}) {
            pts.push_back(Vec3(sx * 0.85f * k, -0.21f * k, sz * 0.42f * k));
            pts.push_back(Vec3(sx * 0.68f * k, 0.21f * k, sz * 0.28f * k));
        }
        ConvexHullShapeSettings s(pts, 0.03f);
        s.mDensity = 1200.0f;
        return s.Create().Get();
    }
    case 1: {   // rouleau de billets : cylindre couché le long de x, rayon 0,34, long 1,24
        CylinderShapeSettings c(0.62f * k, 0.34f * k, 0.04f);
        c.mDensity = 500.0f;
        RotatedTranslatedShapeSettings r(Vec3::sZero(), Quat::sRotation(Vec3::sAxisZ(), 0.5f * JPH_PI), c.Create().Get());
        return r.Create().Get();
    }
    case 2: {   // jeton de casino : disque rayon 0,8, épaisseur 0,16
        Array<Vec3> pts;
        for (int i = 0; i < 48; ++i) {
            float a = 2.0f * JPH_PI * i / 48;
            pts.push_back(Vec3(0.8f * k * std::cos(a), 0.08f * k, 0.8f * k * std::sin(a)));
            pts.push_back(Vec3(0.8f * k * std::cos(a), -0.08f * k, 0.8f * k * std::sin(a)));
        }
        ConvexHullShapeSettings s(pts, 0.03f);
        s.mDensity = 1000.0f;
        return s.Create().Get();
    }
    case 4: {   // tabouret : colonne debout, rayon 0,42, haut 0,9 (corps fixe)
        CylinderShapeSettings c(0.45f * k, 0.42f * k, 0.04f);
        c.mDensity = 700.0f;
        return c.Create().Get();
    }
    default: {  // clé de voiture : boîtier (0,48 × 0,18 × 0,72) et lame (0,14 × 0,06 × 0,68)
        StaticCompoundShapeSettings cs;
        Ref<BoxShapeSettings> fob = new BoxShapeSettings(Vec3(0.24f * k, 0.09f * k, 0.36f * k), 0.03f);
        fob->mDensity = 900.0f;
        Ref<BoxShapeSettings> blade = new BoxShapeSettings(Vec3(0.07f * k, 0.03f * k, 0.34f * k), 0.01f);
        blade->mDensity = 1500.0f;
        cs.AddShape(Vec3(0, 0, -0.25f * k), Quat::sIdentity(), fob);
        cs.AddShape(Vec3(0, -0.03f * k, 0.43f * k), Quat::sIdentity(), blade);
        return cs.Create().Get();
    }
    }
}

/** Repère les pièces figées touchées par une pièce qui bouge (appelé par les threads de Jolt). */
class FreezeListener final : public ContactListener {
public:
    const Tuning *tuning = nullptr;
    float radius = 0.5f;               // rayon des pièces (piles rigides)
    std::mutex lock;
    std::vector<BodyID> toWake;
    long wakeKinds[6] = {0, 0, 0, 0, 0, 0};
    float gravityStep = 0;   // pesanteur × durée d'un sous-pas (voir check)
    std::vector<std::array<float, 17>> wakeSamples;   // diagnostic (banc) : premières pièces portées réveillées

    // normal : de a vers b.
    void check(const Body &a, const Body &b, Vec3Arg normal, float depth) {
        // Vitesses relatives : une pièce figée a une vitesse nulle, une pièce portée celle de son pousseur.
        const Body *frozen = nullptr, *moving = nullptr;
        if (a.IsKinematic() && (a.GetUserData() & COIN_FLAG) && b.IsDynamic()) { frozen = &a; moving = &b; }
        else if (b.IsKinematic() && (b.GetUserData() & COIN_FLAG) && a.IsDynamic()) { frozen = &b; moving = &a; }
        if (!frozen) return;
        // Jolt appelle l'écouteur après avoir ajouté la pesanteur d'un sous-pas à la pièce libre, avant de résoudre le
        // contact : une pièce simplement posée semble tomber à g·dt (100 × 1/240 = 0,42 u/s à 60 pas × 4 sous-pas),
        // plus que wakeApproach. On retire cette part (04/12 : ~210 pièces portées réveillées sans cesse sur la table casino).
        Vec3 rel = moving->GetLinearVelocity() - frozen->GetLinearVelocity()
                 + Vec3(0, gravityStep * moving->GetMotionProperties()->GetGravityFactor(), 0);
        float approach = moving == &b ? -rel.Dot(normal) : rel.Dot(normal);
        bool above = std::fabs(normal.GetY()) > 0.6f
                  && frozen->GetCenterOfMassPosition().GetY() > moving->GetCenterOfMassPosition().GetY();
        bool wake = above ? rel.Length() > tuning->wakeSpeedBelow : approach > tuning->wakeApproach;
        // Pressée (coincée par le pousseur contre le tas) : réveil même sans vitesse.
        bool pressed = !above && depth > tuning->wakePenetration;
        if (pressed) wake = true;
        if (wake) {
            std::lock_guard<std::mutex> lg(lock);
            toWake.push_back(frozen->GetID());
            // Diagnostic (banc) : 0 posée sur une pièce qui bouge, 1 pièce qui arrive, 2 pressée ; +3 si elle était portée.
            int k = above ? 0 : (pressed && approach <= tuning->wakeApproach ? 2 : 1);
            if (frozen->GetLinearVelocity().LengthSq() > 1e-8f) {
                k += 3;
                if (wakeSamples.size() < 24) {
                    Vec3 fp(frozen->GetCenterOfMassPosition()), mp(moving->GetCenterOfMassPosition());
                    Vec3 fv = frozen->GetLinearVelocity(), mv = moving->GetLinearVelocity();
                    wakeSamples.push_back({fp.GetX(), fp.GetY(), fp.GetZ(), mp.GetX(), mp.GetY(), mp.GetZ(),
                                           fv.GetX(), fv.GetY(), fv.GetZ(), mv.GetX(), mv.GetY(), mv.GetZ(),
                                           normal.GetX(), normal.GetY(), normal.GetZ(), depth, (float) (moving->GetUserData() & COIN_FLAG ? 1 : 0)});
                }
            }
            wakeKinds[k]++;
        }
    }
    /** Tranche contre tranche : frottement faible, la pièce poussée glisse et monte sur sa voisine. */
    void rim(const Body &a, const Body &b, Vec3Arg normal, ContactSettings &s) const {
        if (tuning->rimFriction < 0 || !(a.GetUserData() & COIN_FLAG) || !(b.GetUserData() & COIN_FLAG)) return;
        if (std::fabs(normal.GetY()) >= tuning->rimNormalY) return;
        if (tuning->rimStaticSpeed > 0
            && (a.GetLinearVelocity() - b.GetLinearVelocity()).LengthSq() < tuning->rimStaticSpeed * tuning->rimStaticSpeed) return;
        s.mCombinedFriction = tuning->rimFriction;
    }
    /** Pièce posée à plat sur une autre : celle du dessous compte plus lourd pour ce contact (piles rigides). */
    void stack(const Body &a, const Body &b, Vec3Arg normal, ContactSettings &s) const {
        const float k = tuning->stackMassScale;
        if (k >= 1.0f || !(a.GetUserData() & COIN_FLAG) || !(b.GetUserData() & COIN_FLAG)) return;
        if (std::fabs(normal.GetY()) < tuning->stackNormalY) return;
        Vec3 d = Vec3(b.GetCenterOfMassPosition() - a.GetCenterOfMassPosition());
        float off = tuning->stackMaxOffset * radius;
        if (d.GetX() * d.GetX() + d.GetZ() * d.GetZ() > off * off) return;
        if (a.GetCenterOfMassPosition().GetY() < b.GetCenterOfMassPosition().GetY()) { s.mInvMassScale1 = k; s.mInvInertiaScale1 = k; }
        else { s.mInvMassScale2 = k; s.mInvInertiaScale2 = k; }
    }
    /** Pièce contre tout : frottement le plus petit ; bord avant du plateau : sol accrocheur (jetons surtout). */
    float frontZ = 0;
    void material(const Body &a, const Body &b, const ContactManifold &m, ContactSettings &s) const {
        const Tuning &t = *tuning;
        if (!t.coinFrictionMin && t.ledgeDepth <= 0) return;
        float fa = a.GetFriction(), fb = b.GetFriction();
        if (t.ledgeDepth > 0) {
            // Contact avec un corps fixe, sur le dessus (normale verticale), dans la bande du bord avant.
            bool sa = a.IsStatic(), sb = b.IsStatic();
            if ((sa || sb) && std::fabs(m.mWorldSpaceNormal.GetY()) > 0.7f
                && m.GetWorldSpaceContactPointOn1(0).GetZ() > frontZ - t.ledgeDepth
                && m.GetWorldSpaceContactPointOn1(0).GetY() < 0.3f) {
                if (sa) fa = t.ledgeFriction; else fb = t.ledgeFriction;
                s.mCombinedFriction = std::sqrt(fa * fb);
            }
        }
        if (t.coinFrictionMin) {
            auto plainCoin = [](const Body &x) {
                uint64 u = x.GetUserData();
                return (u & COIN_FLAG) && !isChip((int) (uint32) u);
            };
            if (plainCoin(a) || plainCoin(b)) s.mCombinedFriction = std::min(fa, fb);
        }
    }
    void contact(const Body &a, const Body &b, const ContactManifold &m, ContactSettings &s) {
        material(a, b, m, s);
        rim(a, b, m.mWorldSpaceNormal, s);
        stack(a, b, m.mWorldSpaceNormal, s);
        if (tuning->perCoinFreeze) check(a, b, m.mWorldSpaceNormal, m.mPenetrationDepth);
    }
    void OnContactAdded(const Body &a, const Body &b, const ContactManifold &m, ContactSettings &s) override { contact(a, b, m, s); }
    void OnContactPersisted(const Body &a, const Body &b, const ContactManifold &m, ContactSettings &s) override { contact(a, b, m, s); }
};

inline Vec3 pusherOffset(const Pusher &p, float t, const Tuning &tn) {
    if (p.spin != 0) return Vec3::sZero();   // plateau tournant : il tourne sur place
    float u = t / p.period + p.phase;
    float f = u - std::floor(u);
    float smooth = 0.5f * (1.0f - std::cos(u * 2.0f * JPH_PI));
    float tri = 1.0f - std::fabs(1.0f - 2.0f * f);
    float s = p.stroke * (smooth + (tri - smooth) * tn.pusherJerk);
    // Coup sec juste après chaque demi-tour : vers l'avant au bout avancé, vers l'arrière au bout reculé.
    float sinceBack = f * p.period, sinceFront = (f - 0.5f) * p.period;
    if (tn.knockTime > 0) {
        if (sinceFront >= 0 && sinceFront < tn.knockTime) s += tn.knockAmp * std::sin(JPH_PI * sinceFront / tn.knockTime);
        else if (sinceBack < tn.knockTime) s -= tn.knockAmp * std::sin(JPH_PI * sinceBack / tn.knockTime);
    }
    return p.axis * s;
}

struct World {
    // Jolt doit être initialisé avant toute allocation de ses membres : premier membre.
    struct JoltInit { JoltInit() { initJolt(); } } joltInit;
    BPInterface bp;
    ObjVsBP objVsBp;
    LayerPairs pairs;
    PhysicsSystem system;
    TempAllocatorImpl temp{64 * 1024 * 1024};
    JobSystemThreadPool jobs;
    Tuning tuning;
    std::vector<BodyID> statics;
    std::vector<Pusher> pushers;
    std::vector<Coin> coins;
    std::vector<Item> items;
    RefConst<Shape> coinShape;
    RefConst<Shape> chipShape;
    std::vector<float> boardExits;      // x des pièces sorties de la planche par le bas depuis la dernière lecture
    float time = 0;
    float frontZ = 0, winHalfWidth = 0, killY = -5;
    int won = 0, lost = 0;
    double updateMs = 0, otherMs = 0;   // temps passé dans Jolt / dans nos boucles (banc)
    // Détail par phase du pas (ms cumulées depuis la dernière lecture) : 0 poses+pousseurs+portées, 1 réveils avant Jolt,
    // 2 planche, 3 Jolt, 4 gel/réveil après, 5 piles+filet+bornes, 6 pièces tombées. [7] = pas, [8] = corps actifs Jolt (somme).
    double phaseMs[9] = {0, 0, 0, 0, 0, 0, 0, 0, 0};
    long clamped = 0;   // vitesses bornées par clampSpeeds (pièces éjectées) depuis le début
    // Diagnostic (banc) : où les éjections arrivent et leur vitesse la plus forte.
    long clampBoard = 0, clampPusher = 0, clampUp = 0, clampSide = 0;
    float clampMaxUp = 0, clampMaxSide = 0;
    struct Ejection { float t, x, y, z, vx, vy, vz, sinceWake; int kinematicNear; };
    std::vector<Ejection> ejections;   // les premières seulement (banc)
    std::vector<float> wokeAt;         // par indice de corps Jolt
    // Diagnostic (banc) : pourquoi la pièce a été réveillée en dernier. 1 demi-tour (portée), 2 mur ou bord (portée),
    // 3 bousculée (portée), 4 bousculée (figée), 5 pousseur proche, 6 filet, 7 pile (posée sur une pièce réveillée).
    std::vector<uint8_t> wokeWhy;
    std::vector<BodyID> wokeNow;       // réveillées depuis le dernier wakeStacks : on réveille ce qui est posé dessus

    // Grille (x, z) des pièces figées, refaite à la demande : réveiller ce qui est posé sur une pièce ou devant elle ne
    // parcourt plus toutes les pièces (avant : coût = pièces réveillées × toutes les pièces, 5 à 7 ms à 1 200 pièces).
    struct KEnt { uint64 key; Vec3 p; int idx; };
    std::vector<KEnt> kents;
    float kinv = 0.5f;
    int kcell(float v) const { return (int) std::floor(v * kinv) + 100000; }
    void buildKinGrid(const BodyInterface &nl) {
        kents.clear();
        kinv = 1.0f / (2.0f * radius);
        for (size_t i = 0; i < coins.size(); ++i) {
            const Coin &c = coins[i];
            if (c.carrier >= 0 || nl.GetMotionType(c.id) != EMotionType::Kinematic) continue;
            Vec3 p(nl.GetPosition(c.id));
            kents.push_back({((uint64) kcell(p.GetX()) << 32) | (uint32) kcell(p.GetZ()), p, (int) i});
        }
        std::sort(kents.begin(), kents.end(), [](const KEnt &a, const KEnt &b) { return a.key < b.key; });
    }
    /** Pièces figées dont le centre est dans le carré de demi-côté R autour de (x, z). */
    template <class F> void forKin(float x, float z, float R, F &&f) const {
        const int x0 = kcell(x - R), x1 = kcell(x + R), z0 = kcell(z - R), z1 = kcell(z + R);
        for (int cx = x0; cx <= x1; ++cx) {
            const uint64 lo = ((uint64) cx << 32) | (uint32) z0, hi = ((uint64) cx << 32) | (uint32) z1;
            auto it = std::lower_bound(kents.begin(), kents.end(), lo, [](const KEnt &e, uint64 k) { return e.key < k; });
            for (; it != kents.end() && it->key <= hi; ++it) f(*it);
        }
    }
    void markWake(BodyID id, int why = 0) {
        size_t k = id.GetIndex();
        if (wokeAt.size() <= k) { wokeAt.resize(k + 1, -100.0f); wokeWhy.resize(k + 1, 0); }
        wokeAt[k] = time; wokeWhy[k] = (uint8_t) why;
        wokeNow.push_back(id);
    }
    std::vector<int> wonTypes;
    bool pushersFrozen = false;
    FreezeListener listener;
    float radius = 0.5f;
    float halfHeight = 0.075f;
    Board board;
    uint32 rng = 2463534242u;
    float rand01() { rng ^= rng << 13; rng ^= rng >> 17; rng ^= rng << 5; return (rng >> 8) / 16777216.0f; }

    // boxes : [cx,cy,cz, hx,hy,hz, friction, lacet, roulis] * nb (murs en biais et penchés)
    // pushers : [cx,cy,cz, hx,hy,hz, ax,ay,az, stroke, period, phase, spin, friction] * np
    // params : [gravity, coinRadius, coinHalfHeight, frontZ, winHalfWidth, killY, hullSides (0 = réglage), longueur et angle
    //   du rebord, rayon et épaisseur des jetons (échelles), réglage tout fait (applyPreset)] : 12 nombres
    // boardZone : [x0,x1, y0,y1, z0,z1, facteur de pesanteur] ou nullptr
    World(const float *boxes, int nb, const float *pu, int np, const float *params, const Tuning &t0,
          const float *boardZone = nullptr)
        : tuning(withPreset(t0, (int) params[11])) {
        const Tuning &t = tuning;
        // Le fil qui crée le monde (fil physique de l'appli) et ceux de Jolt restent sur les gros cœurs.
        pinToBigCores();
        jobs.SetThreadInitFunction([](int) { pinToBigCores(); });
        jobs.Init(cMaxPhysicsJobs, cMaxPhysicsBarriers, t.jobThreads > 0 ? t.jobThreads
                  : (int) std::clamp<unsigned>(std::thread::hardware_concurrency(), 2u, 4u) - 1);
        system.Init(MAX_COINS + 200, 0, 65536, 32768, bp, objVsBp, pairs);
        float gravity = params[0], halfH = params[2];
        radius = params[1];
        halfHeight = params[2];
        CHIP_RADIUS_SCALE = params[9] > 0 ? params[9] : 1.2f;
        CHIP_HEIGHT_SCALE = params[10] > 0 ? params[10] : 1.25f;
        if (params[6] > 0) tuning.hullSides = (int) params[6];
        listener.tuning = &tuning;
        listener.radius = radius;
        listener.frontZ = params[3];
        if (t.perCoinFreeze || t.rimFriction >= 0 || t.stackMassScale < 1 || t.coinFrictionMin || t.ledgeDepth > 0)
            system.SetContactListener(&listener);
        frontZ = params[3]; winHalfWidth = params[4]; killY = params[5];
        system.SetGravity(Vec3(0, -gravity, 0));
        PhysicsSettings s = system.GetPhysicsSettings();
        s.mPenetrationSlop = t.slop;
        s.mSpeculativeContactDistance = t.speculative;
        s.mMaxPenetrationDistance = 0.08f;
        s.mPointVelocitySleepThreshold = t.sleepVelocity;
        s.mTimeBeforeSleep = t.sleepTime;
        s.mNumVelocitySteps = t.velocitySteps;
        s.mNumPositionSteps = t.positionSteps;
        s.mBaumgarte = t.baumgarte;
        if (t.minRestitutionSpeed > 0) s.mMinVelocityForRestitution = t.minRestitutionSpeed;
        if (t.pairCacheDist > 0) s.mBodyPairCacheMaxDeltaPositionSq = t.pairCacheDist * t.pairCacheDist;
        if (t.preserveDist > 0) s.mContactPointPreserveLambdaMaxDistSq = t.preserveDist * t.preserveDist;
        system.SetPhysicsSettings(s);

        BodyInterface &bi = system.GetBodyInterface();
        for (int i = 0; i < nb; ++i) {
            const float *f = boxes + i * BOX_STRIDE;
            float cr = std::min(0.02f, std::min(f[3], std::min(f[4], f[5])) * 0.5f);
            Quat rot = Quat::sRotation(Vec3::sAxisY(), f[7]) * Quat::sRotation(Vec3::sAxisZ(), f[8]);
            RefConst<Shape> sh;
            const int kind = (int) f[9];
            if (kind == 1) sh = new CylinderShape(f[4], f[3], std::min(0.02f, f[3] * 0.5f));
            else if (kind == 2) {
                sh = new CylinderShape(f[3], f[4], std::min(0.02f, f[4] * 0.5f));
                rot = rot * Quat::sRotation(Vec3::sAxisZ(), 0.5f * JPH_PI);
            } else sh = new BoxShape(Vec3(f[3], f[4], f[5]), cr);
            BodyCreationSettings bs(sh, RVec3(f[0], f[1], f[2]), rot, EMotionType::Static, Layers::STATIC);
            bs.mFriction = f[6];
            bs.mRestitution = t.staticRestitution;
            statics.push_back(bi.CreateAndAddBody(bs, EActivation::DontActivate));
        }
        if (boardZone) {
            board.on = true;
            board.x0 = boardZone[0]; board.x1 = boardZone[1]; board.y0 = boardZone[2];
            board.y1 = boardZone[3]; board.z0 = boardZone[4]; board.z1 = boardZone[5];
            board.gravityFactor = boardZone[6];
        }
        for (int i = 0; i < np; ++i) {
            const float *f = pu + i * 14;
            float cr = std::min(0.02f, std::min(f[3], std::min(f[4], f[5])) * 0.5f);
            RefConst<Shape> shape = new BoxShape(Vec3(f[3], f[4], f[5]), cr);
            // Plateau tournant (spin) : disque de rayon hx, épais de 2 hy, sans rebord.
            if (f[12] != 0) shape = new CylinderShape(f[4], f[3], cr);
            else if (t.lipLength > 0 && t.lipAngle > 0) {
                // Plaque inclinée : arrière au ras du dessus, avant relevé de L·sin(a).
                float L = t.lipLength, a = t.lipAngle, th = 0.07f;
                StaticCompoundShapeSettings cs;
                cs.AddShape(Vec3::sZero(), Quat::sIdentity(), shape);
                Vec3 c(0, f[4] + 0.5f * L * std::sin(a) - th * std::cos(a), f[5] - 0.5f * L * std::cos(a));
                cs.AddShape(c, Quat::sRotation(Vec3::sAxisX(), -a), new BoxShape(Vec3(f[3], th, 0.5f * L), std::min(0.02f, th * 0.5f)));
                shape = cs.Create().Get();
            }
            BodyCreationSettings bs(shape, RVec3(f[0], f[1], f[2]),
                                    Quat::sIdentity(), EMotionType::Kinematic, Layers::MOVING);
            bs.mFriction = f[13];
            bs.mRestitution = t.staticRestitution;
            Pusher p;
            p.id = bi.CreateAndAddBody(bs, EActivation::Activate);
            p.base = Vec3(f[0], f[1], f[2]);
            p.axis = Vec3(f[6], f[7], f[8]).NormalizedOr(Vec3::sAxisZ());
            p.half = Vec3(f[3], f[4], f[5]);
            p.stroke = f[9]; p.period = std::max(0.2f, f[10]); p.phase = f[11]; p.spin = f[12];
            p.offset = pusherOffset(p, 0, tuning);
            bi.SetPosition(p.id, RVec3(p.base + p.offset), EActivation::Activate);
            // Mur racleur : boîte fixe dont le bas affleure le dessus du pousseur, au-dessus de sa largeur.
            float top = f[1] + f[4];
            for (int k = 0; k < nb && p.spin == 0; ++k) {
                const float *bx = boxes + k * BOX_STRIDE;
                if (bx[7] != 0 || bx[8] != 0 || bx[9] != 0) continue;
                if (std::fabs(bx[1] - bx[4] - top) > 0.1f) continue;
                if (bx[0] + bx[3] < f[0] - f[3] || bx[0] - bx[3] > f[0] + f[3]) continue;
                if (bx[2] + bx[5] > f[2] + f[5]) continue;
                p.wallZ = std::max(p.wallZ, bx[2] + bx[5]);
            }
            pushers.push_back(p);
        }

        coinShape = makeCoinShape(radius, halfH);
        chipShape = makeCoinShape(radius * CHIP_RADIUS_SCALE, halfH * CHIP_HEIGHT_SCALE);
    }

    static Tuning withPreset(Tuning t, int preset) { applyPreset(t, preset); return t; }

    RefConst<Shape> makeCoinShape(float r, float halfH) const {
        float cr = std::min(tuning.convexRadius, halfH * 0.6f);
        const int sides = tuning.hullSides;
        if (sides >= 6) {
            Array<Vec3> pts;
            // Rayon ajusté pour que l'aire du polygone égale celle du disque.
            float rr = r * std::sqrt(2.0f * JPH_PI / (sides * std::sin(2.0f * JPH_PI / sides)));
            // Tranche en biseau : faces en retrait, pointe au milieu de l'épaisseur.
            float bevel = std::clamp(tuning.rimBevel, 0.0f, 1.0f) * halfH;
            for (int k = 0; k < sides; ++k) {
                float a = 2.0f * JPH_PI * k / sides, ca = std::cos(a), sa = std::sin(a);
                pts.push_back(Vec3((rr - bevel) * ca, halfH, (rr - bevel) * sa));
                pts.push_back(Vec3((rr - bevel) * ca, -halfH, (rr - bevel) * sa));
                if (bevel > 0) pts.push_back(Vec3(rr * ca, 0, rr * sa));
            }
            ConvexHullShapeSettings hs(pts, cr);
            hs.mDensity = tuning.coinDensity;
            return hs.Create().Get();
        }
        CylinderShapeSettings cs(halfH, r, cr);
        cs.mDensity = tuning.coinDensity;
        return cs.Create().Get();
    }

    ~World() {
        BodyInterface &bi = system.GetBodyInterface();
        auto drop = [&](BodyID id) { bi.RemoveBody(id); bi.DestroyBody(id); };
        for (auto &c : coins) drop(c.id);
        for (auto &it : items) drop(it.id);
        for (auto &p : pushers) drop(p.id);
        for (auto id : statics) drop(id);
    }

    int addCoin(float x, float y, float z, float qx, float qy, float qz, float qw,
                float vx, float vy, float vz, int type, bool awake) {
        if (coins.size() >= MAX_COINS) return -1;
        BodyCreationSettings bs(isChip(type) ? chipShape : coinShape, RVec3(x, y, z), Quat(qx, qy, qz, qw).Normalized(),
                                EMotionType::Dynamic, Layers::MOVING);
        const bool chip = isChip(type);
        bs.mFriction = chip && tuning.chipFriction >= 0 ? tuning.chipFriction : tuning.coinFriction;
        bs.mRestitution = chip && tuning.chipRestitution >= 0 ? tuning.chipRestitution : tuning.coinRestitution;
        bs.mLinearDamping = tuning.linearDamping;
        bs.mAngularDamping = tuning.angularDamping;
        bs.mMotionQuality = EMotionQuality::LinearCast;
        bs.mLinearVelocity = Vec3(vx, vy, vz);
        bs.mUserData = COIN_FLAG | (uint64) (uint32) type;
        bs.mAllowDynamicOrKinematic = true;
        bs.mInertiaMultiplier = tuning.inertiaMultiplier;
        BodyID id = system.GetBodyInterface().CreateAndAddBody(bs, awake ? EActivation::Activate : EActivation::DontActivate);
        if (id.IsInvalid()) return -1;
        if (id.GetIndex() < carrierOf.size()) carrierOf[id.GetIndex()] = -1;   // indice de corps réutilisé
        coins.push_back({id, type});
        coins.back().prevP = Vec3(x, y, z);
        coins.back().prevQ = Quat(qx, qy, qz, qw).Normalized();
        return (int) coins.size() - 1;
    }

    /** Tour de [n] pièces de [type] empilées tout droit, pied à la hauteur [y0], endormie ; rend le nombre posé. */
    int addTower(float x, float y0, float z, int n, int type) {
        float hh = halfHeight * (isChip(type) ? CHIP_HEIGHT_SCALE : 1.0f);
        int added = 0;
        for (int k = 0; k < n; ++k)
            if (addCoin(x, y0 + hh + (float) k * 2 * hh * 1.0005f, z, 0, 0, 0, 1, 0, 0, 0, type, false) >= 0) added++;
        return added;
    }

    int addItem(int kind, float x, float y, float z, float qx, float qy, float qz, float qw,
                float vx, float vy, float vz, bool awake) {
        if (items.size() >= MAX_ITEMS) return -1;
        // Le tabouret est fixé au sol : il ne bouge jamais, seuls les jetons posés dessus tombent.
        bool fixed = kind == STOOL_KIND;
        BodyCreationSettings bs(itemShape(kind), RVec3(x, y, z), Quat(qx, qy, qz, qw).Normalized(),
                                fixed ? EMotionType::Static : EMotionType::Dynamic, fixed ? Layers::STATIC : Layers::MOVING);
        bs.mFriction = 0.5f;
        bs.mRestitution = 0.0f;
        bs.mLinearDamping = tuning.linearDamping;
        bs.mAngularDamping = tuning.angularDamping;
        bs.mMotionQuality = EMotionQuality::LinearCast;
        bs.mLinearVelocity = Vec3(vx, vy, vz);
        BodyID id = system.GetBodyInterface().CreateAndAddBody(bs, awake && !fixed ? EActivation::Activate : EActivation::DontActivate);
        if (id.IsInvalid()) return -1;
        items.push_back({id, kind});
        items.back().prevP = Vec3(x, y, z);
        items.back().prevQ = Quat(qx, qy, qz, qw).Normalized();
        return (int) items.size() - 1;
    }

    void step(float dt) {
        auto tStart = std::chrono::steady_clock::now();
        auto lapT = tStart;
        auto lap = [&](int k) { auto n = std::chrono::steady_clock::now(); phaseMs[k] += std::chrono::duration<double, std::milli>(n - lapT).count(); lapT = n; };
        // Sans verrou : tout ce qui suit tourne sur ce fil, hors de Jolt::Update (l'écouteur de contacts n'écrit que pendant Update).
        BodyInterface &bi = system.GetBodyInterfaceNoLock();
        refreshPushers();
        if (!pushersFrozen) time += dt;
        // Poses avant ce pas : le dessin glisse de celles-ci aux nouvelles (physique à 60 pas/s, dessin non synchronisé).
        {
            const BodyInterface &nl = system.GetBodyInterfaceNoLock();
            RVec3 pos; Quat q;
            for (auto &c : coins) { nl.GetPositionAndRotation(c.id, pos, q); c.prevP = Vec3(pos); c.prevQ = q; }
            for (auto &it : items) { nl.GetPositionAndRotation(it.id, pos, q); it.prevP = Vec3(pos); it.prevQ = q; }
        }
        for (auto &p : pushers) {
            p.prevPos = p.base + p.offset;
            p.prevAngle = p.angle;
            Vec3 before = p.offset;
            p.offset = pusherOffset(p, time, tuning);
            p.delta = p.offset - before;
            p.vel = dt > 0 ? p.delta / dt : Vec3::sZero();
            if (!pushersFrozen) p.angle += p.spin * dt;
            bi.MoveKinematic(p.id, RVec3(p.base + p.offset), Quat::sRotation(Vec3::sAxisY(), p.angle), dt);
        }
        if (tuning.carry) moveCarried(bi, dt);
        lap(0);
        if (tuning.perCoinFreeze) { wakeNearPushers(bi); wakeAheadOfHits(bi, dt); }
        wakeStacks(bi);
        lap(1);
        if (board.on) updateBoard(bi, dt);
        lap(2);
        auto t0 = std::chrono::steady_clock::now();
        listener.gravityStep = !tuning.wakeGravityStep ? 0.0f : system.GetGravity().Length() * dt / (float) std::max(1, tuning.collisionSteps);
        system.Update(dt, tuning.collisionSteps, &temp, &jobs);
        auto t1 = std::chrono::steady_clock::now();
        updateMs += std::chrono::duration<double, std::milli>(t1 - t0).count();
        lap(3);
        refreshPushers();
        phaseMs[7] += 1; phaseMs[8] += (double) system.GetNumActiveBodies(EBodyType::RigidBody);
        if (tuning.perCoinFreeze) updateFreeze(bi, dt);
        lap(4);
        wakeStacks(bi);
        if (tuning.rescue) rescueFromPushers(bi);
        clampSpeeds(bi);
        lap(5);
        // Pièces tombées : devant entre les bords = gagnées, ailleurs = perdues.
        for (size_t i = 0; i < coins.size();) {
            RVec3 pos = bi.GetPosition(coins[i].id);
            if (pos.GetY() < killY) {
                bool win = pos.GetZ() > frontZ && std::fabs(pos.GetX()) < winHalfWidth;
                if (win) { won++; wonTypes.push_back(coins[i].type); } else lost++;
                bi.RemoveBody(coins[i].id);
                bi.DestroyBody(coins[i].id);
                coins[i] = coins.back();
                coins.pop_back();
            } else ++i;
        }
        // Objets tombés : devant = gagnés (type 100 + sorte), ailleurs = perdus.
        for (size_t i = 0; i < items.size();) {
            RVec3 pos = bi.GetPosition(items[i].id);
            if (pos.GetY() < killY) {
                if (pos.GetZ() > frontZ && std::fabs(pos.GetX()) < winHalfWidth) wonTypes.push_back(100 + items[i].kind);
                bi.RemoveBody(items[i].id);
                bi.DestroyBody(items[i].id);
                items[i] = items.back();
                items.pop_back();
            } else ++i;
        }
        lap(6);
        otherMs += std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - tStart).count()
                 - std::chrono::duration<double, std::milli>(t1 - t0).count();
    }

    /** Une pièce éjectée (écrasée, enfoncée dans une autre) ne s'envole pas : vitesse montante et latérale bornées. */
    void clampSpeeds(BodyInterface &bi) {
        for (auto &c : coins) {
            if (bi.GetMotionType(c.id) != EMotionType::Dynamic || !bi.IsActive(c.id)) continue;
            Vec3 v = bi.GetLinearVelocity(c.id);
            float h = std::sqrt(v.GetX() * v.GetX() + v.GetZ() * v.GetZ());
            if (v.GetY() <= tuning.maxUpSpeed && h <= tuning.maxSideSpeed) continue;
            clamped++;
            if (c.inBoard) clampBoard++;
            else {
                RVec3 pos = bi.GetPosition(c.id);
                for (auto &p : pushers) if (nearPusher(p, pos)) { clampPusher++; break; }
            }
            if (v.GetY() > tuning.maxUpSpeed) clampUp++;
            if (h > tuning.maxSideSpeed) clampSide++;
            clampMaxUp = std::max(clampMaxUp, v.GetY());
            if (ejections.size() < 40) {
                RVec3 pos = bi.GetPosition(c.id);
                size_t k = c.id.GetIndex();
                float since = k < wokeAt.size() ? time - wokeAt[k] : 999.0f;
                int kin = 0;
                for (auto &o : coins) {
                    if (o.id == c.id || bi.GetMotionType(o.id) != EMotionType::Kinematic) continue;
                    if ((Vec3(bi.GetPosition(o.id)) - Vec3(pos)).Length() < 2.2f * radius) kin++;
                }
                ejections.push_back({time, (float) pos.GetX(), (float) pos.GetY(), (float) pos.GetZ(),
                                     v.GetX(), v.GetY(), v.GetZ(), since, kin});
            }
            clampMaxSide = std::max(clampMaxSide, h);
            float k = h > tuning.maxSideSpeed ? tuning.maxSideSpeed / h : 1.0f;
            bi.SetLinearVelocity(c.id, Vec3(v.GetX() * k, std::min(v.GetY(), tuning.maxUpSpeed), v.GetZ() * k));
        }
    }

    /**
     * Filet de sécurité : une pièce écrasée à travers un pousseur (gros tas, pièce coincée sous la vitre)
     * se retrouve dedans ; on la remet posée sur son dessus, immobile.
     */
    void rescueFromPushers(BodyInterface &bi) {
        for (auto &c : coins) {
            RVec3 pos = bi.GetPosition(c.id);
            for (auto &p : pushers) {
                if (p.spin != 0) continue;
                Vec3 d = Vec3(pos) - (p.base + p.offset);
                if (std::fabs(d.GetX()) < p.half.GetX() - 0.05f && std::fabs(d.GetZ()) < p.half.GetZ() - 0.05f
                    && std::fabs(d.GetY()) < p.half.GetY() - 0.03f) {
                    RVec3 top(pos.GetX(), (p.base + p.offset).GetY() + p.half.GetY() + 0.12f, pos.GetZ());
                    if (bi.GetMotionType(c.id) != EMotionType::Dynamic)
                        { bi.SetMotionType(c.id, EMotionType::Dynamic, EActivation::Activate); markWake(c.id, 6); }
                    setCarrier(c, -1);
                    bi.SetPositionAndRotation(c.id, top, Quat::sIdentity(), EActivation::Activate);
                    bi.SetLinearAndAngularVelocity(c.id, Vec3::sZero(), Vec3::sZero());
                    c.rest = 0;
                    break;
                }
            }
        }
    }

    /** Le pousseur ne touche pas les pièces figées (cinématique contre cinématique) : on réveille celles qu'il approche. */
    void refreshPushers() {
        const BodyInterface &nl = system.GetBodyInterfaceNoLock();
        for (auto &p : pushers) { p.cc = Vec3(nl.GetPosition(p.id)); p.he = nl.GetShape(p.id)->GetLocalBounds().GetExtent(); }
    }
    bool nearPusher(const Pusher &p, RVec3Arg pos) const {
        const Vec3 c = p.cc, he = p.he;
        Vec3 d = Vec3(pos) - c;
        float m = radius + 0.5f;
        if (p.spin != 0) {
            // Plateau tournant à fleur du sol : seules les pièces posées dessus le sentent.
            float r = he.GetX() + 0.3f * radius;
            return d.GetX() * d.GetX() + d.GetZ() * d.GetZ() < r * r && d.GetY() > 0 && d.GetY() < he.GetY() + tuning.carryMaxHeight + 1.0f;
        }
        Vec3 a = p.axis.Abs();
        float mx = m + a.GetX() * 0.5f, mz = m + a.GetZ() * 0.5f;   // marge plus large dans le sens de la poussée
        return std::fabs(d.GetX()) < he.GetX() + mx && std::fabs(d.GetZ()) < he.GetZ() + mz
            && d.GetY() > -he.GetY() - m && d.GetY() < he.GetY() + 1.0f;
    }

    void wakeNearPushers(BodyInterface &bi) {
        for (auto &c : coins) {
            if (c.carrier >= 0 || bi.GetMotionType(c.id) != EMotionType::Kinematic) continue;
            RVec3 pos = bi.GetPosition(c.id);
            if (tuning.carry) {
                int deck = carryDeck(pos);
                if (deck >= 0 && pushers[(size_t) deck].spin != 0) { setCarrier(c, deck); continue; }
            }
            for (auto &p : pushers) {
                if (nearPusher(p, pos)) { bi.SetMotionType(c.id, EMotionType::Dynamic, EActivation::Activate); markWake(c.id, 5); c.rest = 0; break; }
            }
        }
    }

    /**
     * Planche vitrée : pesanteur de la zone tant que la pièce y est ; une pièce qui reste bloquée
     * (coincée contre une voisine) reçoit une pichenette de côté.
     */
    void updateBoard(BodyInterface &bi, float dt) {
        for (auto &c : coins) {
            if (bi.GetMotionType(c.id) != EMotionType::Dynamic) continue;
            RVec3 pos = bi.GetPosition(c.id);
            bool in = board.contains(pos);
            if (in != c.inBoard) {
                // Sortie par le bas : une seule fois par pièce (elle peut rebondir sur la limite).
                if (!in && !c.exited && pos.GetY() <= board.y0 + 0.05f) {
                    c.exited = true;
                    if (boardExits.size() < MAX_EXITS) boardExits.push_back((float) pos.GetX());
                }
                bi.SetGravityFactor(c.id, in ? board.gravityFactor : 1.0f);
                c.inBoard = in;
                c.stuck = 0;
            }
            if (!in) continue;
            c.stuck = bi.GetLinearVelocity(c.id).Length() < 0.8f ? c.stuck + dt : 0;
            if (c.stuck > 0.4f) {
                float side = rand01() < 0.5f ? -1.0f : 1.0f;
                bi.SetLinearVelocity(c.id, Vec3(side * (1.5f + rand01()), 1.2f, 0));
                bi.ActivateBody(c.id);
                c.stuck = 0;
            }
        }
    }

    void updateFreeze(BodyInterface &bi, float dt) {
        std::vector<BodyID> wake;
        { std::lock_guard<std::mutex> g(listener.lock); wake.swap(listener.toWake); }
        released.clear();
        for (BodyID id : wake) {
            if (bi.IsAdded(id) && bi.GetMotionType(id) == EMotionType::Kinematic) {
                size_t k = id.GetIndex();
                int carrier = k < carrierOf.size() ? carrierOf[k] : -1;
                bi.SetMotionType(id, EMotionType::Dynamic, EActivation::Activate);
                markWake(id, carrier >= 0 ? 3 : 4);
                if (carrier >= 0) {
                    releaseVel(bi, id, pushers[(size_t) carrier]);
                    carrierOf[k] = -1;
                    released.push_back({Vec3(bi.GetPosition(id)), carrier});
                }
            }
        }
        releaseAbove(bi);
        for (auto &c : coins) if (c.carrier >= 0 && (c.id.GetIndex() >= carrierOf.size() || carrierOf[c.id.GetIndex()] < 0)) c.carrier = -1;
        for (auto &c : coins) {
            if (bi.GetMotionType(c.id) != EMotionType::Dynamic) { c.rest = 0; continue; }
            if (c.inBoard) { c.rest = 0; continue; }
            bool still = !bi.IsActive(c.id)
                || (bi.GetLinearVelocity(c.id).Length() < tuning.freezeVelocity
                    && bi.GetAngularVelocity(c.id).Length() < tuning.freezeAngular);
            Vec3 up = bi.GetRotation(c.id).RotateAxisY();
            float tilt = std::acos(std::min(1.0f, std::fabs(up.GetY()))) * 57.2958f;
            if (tuning.tipAccel > 0 && tilt > tuning.tipFromTilt && bi.GetLinearVelocity(c.id).Length() < 0.6f) {
                // Coucher vers le côté le plus proche (face du dessus vers le haut ou vers le bas).
                Vec3 target = up.GetY() >= 0 ? Vec3::sAxisY() : -Vec3::sAxisY();
                Vec3 axis = up.Cross(target);
                if (axis.LengthSq() > 1e-6f) {
                    bi.SetAngularVelocity(c.id, bi.GetAngularVelocity(c.id) + axis.Normalized() * (tuning.tipAccel * dt));
                    bi.ActivateBody(c.id);
                }
            }
            RVec3 pos = bi.GetPosition(c.id);
            int deck = tuning.carry ? carryDeck(pos) : -1;
            if (deck >= 0) {
                // Sur un pousseur : immobile par rapport à lui.
                const Pusher &p = pushers[(size_t) deck];
                still = (bi.GetLinearVelocity(c.id) - deckVel(p, Vec3(pos))).Length() < tuning.freezeVelocity
                     && (bi.GetAngularVelocity(c.id) - deckSpin(p)).Length() < tuning.freezeAngular;
                c.rest = still ? c.rest + dt : 0;
                if (c.rest < tuning.carryRest || tilt > tuning.freezeMaxTilt || !carryTime(p)) continue;
                bi.SetMotionType(c.id, EMotionType::Kinematic, EActivation::Activate);
                releaseVel(bi, c.id, p);
                setCarrier(c, deck);
                c.rest = 0;
                continue;
            }
            c.rest = still ? c.rest + dt : 0;
            if (c.rest < tuning.freezeTime || tilt > tuning.freezeMaxTilt) continue;
            bool near = false;
            for (auto &p : pushers) if (nearPusher(p, pos)) { near = true; break; }
            if (near) continue;
            bi.SetLinearAndAngularVelocity(c.id, Vec3::sZero(), Vec3::sZero());
            bi.SetMotionType(c.id, EMotionType::Kinematic, EActivation::DontActivate);
            // Endormie pour Jolt : sinon il la recherche dans la grille à chaque sous-pas pour rien.
            bi.DeactivateBody(c.id);
        }
    }

    std::vector<int> carrierOf;        // par indice de corps Jolt : pousseur qui porte la pièce (-1 = aucun)
    /** Vitesse du dessus du pousseur à cet endroit (plateau tournant : vitesse de rotation × distance au centre). */
    Vec3 deckVel(const Pusher &p, Vec3Arg pos) const {
        if (p.spin == 0) return p.vel;
        Vec3 d = pos - (p.base + p.offset);
        return Vec3(p.spin * d.GetZ(), 0, -p.spin * d.GetX());
    }
    Vec3 deckSpin(const Pusher &p) const { return Vec3(0, p.spin, 0); }
    /** Pièce lâchée par son pousseur : elle part à la vitesse du dessus, là où elle est. */
    void releaseVel(BodyInterface &bi, BodyID id, const Pusher &p) {
        bi.SetLinearAndAngularVelocity(id, deckVel(p, Vec3(bi.GetPosition(id))), deckSpin(p));
    }
    void setCarrier(Coin &c, int p) {
        c.carrier = p;
        size_t k = c.id.GetIndex();
        if (carrierOf.size() <= k) carrierOf.resize(k + 1, -1);
        carrierOf[k] = p;
    }

    /** Hors des demi-tours : la pièce peut être portée (le dessus avance sans à-coup, rien ne glisse). */
    bool carryTime(const Pusher &p) const {
        if (pushersFrozen || p.spin != 0) return true;
        float u = time / p.period + p.phase;
        float f = u - std::floor(u);
        // Temps depuis le dernier demi-tour et jusqu'au prochain (demi-tours à f = 0 et 0,5).
        if (!tuning.carryRetreat && f >= 0.5f) return false;   // recul : le mur racle, tout reste libre
        float since = (f < 0.5f ? f : f - 0.5f) * p.period;
        float until = 0.5f * p.period - since;
        return since > tuning.carryAfter && until > tuning.carryBefore;
    }

    /** Pousseur dont le dessus porte cette position (assez loin du mur et du bord avant), sinon -1. */
    int carryDeck(RVec3Arg pos) const {
        for (size_t i = 0; i < pushers.size(); ++i) {
            const Pusher &p = pushers[i];
            Vec3 c = p.base + p.offset;
            Vec3 d = Vec3(pos) - c;
            float top = p.half.GetY();
            if (d.GetY() < top || d.GetY() > top + tuning.carryMaxHeight) continue;
            if (p.spin != 0) {
                // Plateau tournant : la pièce est presque entièrement sur le disque.
                float rr = p.half.GetX() - 0.5f * radius;
                if (d.GetX() * d.GetX() + d.GetZ() * d.GetZ() > rr * rr) continue;
                return (int) i;
            }
            if (std::fabs(d.GetX()) > p.half.GetX() - 0.3f * radius) continue;
            float z = (float) pos.GetZ();
            float front = c.GetZ() + p.half.GetZ();
            if (z + radius > front - tuning.carryEdgeMargin) continue;
            float ahead = std::min(0.0f, p.vel.GetZ()) * tuning.carryLookahead;   // recul seulement
            if (z - radius + ahead < p.wallZ + tuning.carryWallMargin) continue;
            return (int) i;
        }
        return -1;
    }

    /** Pièces portées : déplacées avec leur pousseur, libérées aux demi-tours, près du mur ou du bord. */
    void moveCarried(BodyInterface &bi, float dt) {
        released.clear();
        for (auto &c : coins) {
            if (c.carrier < 0) continue;
            const Pusher &p = pushers[(size_t) c.carrier];
            RVec3 pos; Quat q;
            bi.GetPositionAndRotation(c.id, pos, q);
            RVec3 next = pos + p.delta;
            if (p.spin != 0) {
                // Plateau tournant : la pièce tourne avec lui autour de son centre.
                Quat r = Quat::sRotation(Vec3::sAxisY(), p.angle - p.prevAngle);
                Vec3 ctr = p.base + p.offset;
                next = RVec3(ctr + r * (Vec3(pos) - ctr));
                q = (r * q).Normalized();
            }
            if (!carryTime(p) || carryDeck(next) != c.carrier) {
                bool turn = !carryTime(p);
                if (!turn) released.push_back({Vec3(pos), c.carrier});
                bi.SetMotionType(c.id, EMotionType::Dynamic, EActivation::Activate);
                releaseVel(bi, c.id, p);
                markWake(c.id, turn ? 1 : 2);
                setCarrier(c, -1);
                c.rest = 0;
                continue;
            }
            bi.MoveKinematic(c.id, next, q, dt);
        }
        releaseAbove(bi);
    }

    /** Pièces portées libérées ce pas (position, pousseur) : départ de la contagion vers le haut. */
    std::vector<std::pair<Vec3, int>> released;

    /** Libère les pièces portées posées sur une pièce libérée (empreintes qui se recouvrent, plus haut), de proche en proche. */
    struct Mover { Vec3 p, v; float r, h; };
    std::vector<Mover> movers;

    /**
     * Pièces figées qu'une pièce libre va toucher pendant ce pas en fonçant dessus (approche > wakeApproach) :
     * réveillées avant le pas. Approche comme le contact la verra : verticale si l'une est posée sur l'autre,
     * horizontale (ligne des centres) si elles se touchent par la tranche.
     */
    void wakeAheadOfHits(BodyInterface &bi, float dt) {
        if (!tuning.wakeAhead) return;
        const BodyInterface &nl = system.GetBodyInterfaceNoLock();
        movers.clear();
        const float minV2 = tuning.wakeApproach * tuning.wakeApproach;
        for (auto &c : coins) {
            if (nl.GetMotionType(c.id) != EMotionType::Dynamic || !nl.IsActive(c.id)) continue;
            Vec3 v = nl.GetLinearVelocity(c.id);
            if (v.LengthSq() < minV2) continue;
            bool chip = isChip(c.type);
            movers.push_back({Vec3(nl.GetPosition(c.id)), v, radius * (chip ? CHIP_RADIUS_SCALE : 1.0f),
                              halfHeight * (chip ? CHIP_HEIGHT_SCALE : 1.0f)});
        }
        if (movers.empty()) return;
        buildKinGrid(nl);
        const float maxRo = radius * std::max(1.0f, CHIP_RADIUS_SCALE);
        for (auto &m : movers) {
            const float R = m.r + maxRo + m.v.Length() * dt + 0.05f;
            forKin(m.p.GetX(), m.p.GetZ(), R, [&](const KEnt &e) {
                Coin &o = coins[(size_t) e.idx];
                if (nl.GetMotionType(o.id) != EMotionType::Kinematic) return;   // déjà réveillée par un autre
                bool chip = isChip(o.type);
                float ro = radius * (chip ? CHIP_RADIUS_SCALE : 1.0f), ho = halfHeight * (chip ? CHIP_HEIGHT_SCALE : 1.0f);
                Vec3 d = e.p - m.p;
                float reach = m.r + ro + m.v.Length() * dt + 0.05f;
                if (d.LengthSq() > reach * reach) return;
                float approach;
                if (std::fabs(d.GetY()) > 0.5f * (m.h + ho)) approach = d.GetY() < 0 ? -m.v.GetY() : m.v.GetY();
                else {
                    float lh = std::sqrt(d.GetX() * d.GetX() + d.GetZ() * d.GetZ());
                    if (lh < 1e-4f) return;
                    approach = (m.v.GetX() * d.GetX() + m.v.GetZ() * d.GetZ()) / lh;
                }
                if (approach < tuning.wakeApproach) return;
                bi.SetMotionType(o.id, EMotionType::Dynamic, EActivation::Activate);
                o.rest = 0;
                markWake(o.id, 4);
            });
        }
    }

    /**
     * Piles : chaque pièce réveillée depuis le dernier appel réveille, immobiles, les pièces figées posées sur elle
     * (centre au-dessus de son disque, une épaisseur plus haut), et ainsi de suite jusqu'en haut de la pile.
     */
    void wakeStacks(BodyInterface &bi) {
        if (!tuning.wakeAbove || wokeNow.empty()) { wokeNow.clear(); return; }
        buildKinGrid(bi);
        for (size_t s = 0; s < wokeNow.size(); ++s) {
            BodyID id = wokeNow[s];
            if (!bi.IsAdded(id) || bi.GetMotionType(id) != EMotionType::Dynamic) continue;
            bool chip = isChip((int) (uint32) bi.GetUserData(id));
            float rc = radius * (chip ? CHIP_RADIUS_SCALE : 1.0f), hc = halfHeight * (chip ? CHIP_HEIGHT_SCALE : 1.0f);
            Vec3 p = Vec3(bi.GetPosition(id));
            forKin(p.GetX(), p.GetZ(), rc, [&](const KEnt &e) {
                Coin &o = coins[(size_t) e.idx];
                if (bi.GetMotionType(o.id) != EMotionType::Kinematic) return;   // réveillée entre-temps
                Vec3 q = e.p;
                float gap = hc + halfHeight * (isChip(o.type) ? CHIP_HEIGHT_SCALE : 1.0f);
                float dy = q.GetY() - p.GetY();
                if (dy < 0.5f * gap || dy > 1.5f * gap) return;
                float dx = q.GetX() - p.GetX(), dz = q.GetZ() - p.GetZ();
                if (dx * dx + dz * dz > rc * rc) return;
                bi.SetMotionType(o.id, EMotionType::Dynamic, EActivation::Activate);
                o.rest = 0;
                markWake(o.id, 7);   // ajoutée à wokeNow : ce qui est posé sur elle suivra
            });
        }
        wokeNow.clear();
    }

    void releaseAbove(BodyInterface &bi) {
        if (!tuning.carryReleaseAbove) return;
        for (size_t s = 0; s < released.size(); ++s) {
            Vec3 at = released[s].first;
            int carrier = released[s].second;
            for (auto &o : coins) {
                if (o.carrier != carrier) continue;
                size_t k = o.id.GetIndex();
                if (k >= carrierOf.size() || carrierOf[k] != carrier) continue;
                Vec3 q = Vec3(bi.GetPosition(o.id));
                if (q.GetY() <= at.GetY() + 0.02f) continue;
                float dx = q.GetX() - at.GetX(), dz = q.GetZ() - at.GetZ();
                if (dx * dx + dz * dz > 4 * radius * radius) continue;
                bi.SetMotionType(o.id, EMotionType::Dynamic, EActivation::Activate);
                releaseVel(bi, o.id, pushers[(size_t) carrier]);
                markWake(o.id, 3);
                setCarrier(o, -1);
                o.rest = 0;
                released.push_back({q, carrier});
            }
        }
    }

    int carriedCount() const { int n = 0; for (auto &c : coins) if (c.carrier >= 0) n++; return n; }

    /**
     * Tas en vrac lâché au départ : pousseurs arrêtés, la physique tasse les pièces (au plus maxSteps pas, arrêt dès
     * que presque tout est figé ou endormi) ; ce qui tombe pendant ce temps ne compte pas. Renvoie les pas faits.
     */
    int settle(float dt, int maxSteps) {
        pushersFrozen = true;
        int n = 0;
        while (n < maxSteps) {
            step(dt);
            n++;
            if (n >= 30 && freeActiveCount() <= std::max(2, (int) coins.size() / 100)) break;
        }
        pushersFrozen = false;
        won = 0; lost = 0; wonTypes.clear(); boardExits.clear();
        return n;
    }

    /** Pièces libres en mouvement (ni figées ni portées) : ce qui coûte. */
    int freeActiveCount() const {
        const BodyInterface &bi = system.GetBodyInterfaceNoLock();
        int n = 0;
        for (auto &c : coins) if (bi.GetMotionType(c.id) == EMotionType::Dynamic && bi.IsActive(c.id)) n++;
        return n;
    }

    int frozenCount() const {
        const BodyInterface &bi = system.GetBodyInterfaceNoLock();
        int n = 0;
        for (auto &c : coins) if (bi.GetMotionType(c.id) == EMotionType::Kinematic) n++;
        return n;
    }

    /**
     * out : [n, won, lost, nTypes, (pusher x,y,z,angle)*P, (x,y,z,qx,qy,qz,qw,type)*N, nItems, (x,y,z,qx,qy,qz,qw,sorte)*I,
     * nSorties, x*S] ; remet les compteurs à zéro.
     */
    int read(float *out, size_t cap, int *types, int typeCap, int *nTypesOut) {
        size_t header = 4 + pushers.size() * 4;
        size_t reserve = 1 + MAX_ITEMS * 8 + 1 + MAX_EXITS;
        size_t maxCoins = cap > header + reserve ? (cap - header - reserve) / 8 : 0;
        size_t n = std::min(coins.size(), maxCoins);
        int nTypes = std::min<int>(typeCap, (int) wonTypes.size());
        for (int i = 0; i < nTypes; ++i) types[i] = wonTypes[i];
        out[0] = (float) n; out[1] = (float) won; out[2] = (float) lost; out[3] = (float) nTypes;
        won = 0; lost = 0; wonTypes.clear();
        *nTypesOut = nTypes;
        float *o = out + 4;
        for (auto &p : pushers) {
            Vec3 pos = p.base + p.offset;
            o[0] = pos.GetX(); o[1] = pos.GetY(); o[2] = pos.GetZ(); o[3] = p.angle;
            o += 4;
        }
        const BodyInterface &bi = system.GetBodyInterfaceNoLock();
        for (size_t i = 0; i < n; ++i) {
            RVec3 pos; Quat q;
            bi.GetPositionAndRotation(coins[i].id, pos, q);
            o[0] = (float) pos.GetX(); o[1] = (float) pos.GetY(); o[2] = (float) pos.GetZ();
            o[3] = q.GetX(); o[4] = q.GetY(); o[5] = q.GetZ(); o[6] = q.GetW();
            o[7] = (float) coins[i].type;
            o += 8;
        }
        o[0] = (float) items.size();
        o += 1;
        for (auto &it : items) {
            RVec3 pos; Quat q;
            bi.GetPositionAndRotation(it.id, pos, q);
            o[0] = (float) pos.GetX(); o[1] = (float) pos.GetY(); o[2] = (float) pos.GetZ();
            o[3] = q.GetX(); o[4] = q.GetY(); o[5] = q.GetZ(); o[6] = q.GetW();
            o[7] = (float) it.kind;
            o += 8;
        }
        o[0] = (float) boardExits.size();
        for (size_t i = 0; i < boardExits.size(); ++i) o[1 + i] = boardExits[i];
        boardExits.clear();
        return (int) n;
    }

    /**
     * Poses d'avant le dernier pas, dans le même ordre que [read] : (x, y, z, angle) par pousseur,
     * puis 7 flottants (x, y, z, qx, qy, qz, qw) par pièce et par objet. Rend le nombre de pièces écrites.
     */
    int readPrev(float *out, size_t cap) {
        size_t head = pushers.size() * 4 + items.size() * 7;
        size_t n = cap > head ? std::min(coins.size(), (cap - head) / 7) : 0;
        float *o = out;
        for (auto &p : pushers) {
            o[0] = p.prevPos.GetX(); o[1] = p.prevPos.GetY(); o[2] = p.prevPos.GetZ(); o[3] = p.prevAngle;
            o += 4;
        }
        for (size_t i = 0; i < n; ++i) {
            const Coin &c = coins[i];
            o[0] = c.prevP.GetX(); o[1] = c.prevP.GetY(); o[2] = c.prevP.GetZ();
            o[3] = c.prevQ.GetX(); o[4] = c.prevQ.GetY(); o[5] = c.prevQ.GetZ(); o[6] = c.prevQ.GetW();
            o += 7;
        }
        for (auto &it : items) {
            o[0] = it.prevP.GetX(); o[1] = it.prevP.GetY(); o[2] = it.prevP.GetZ();
            o[3] = it.prevQ.GetX(); o[4] = it.prevQ.GetY(); o[5] = it.prevQ.GetZ(); o[6] = it.prevQ.GetW();
            o += 7;
        }
        return (int) n;
    }
};

} // namespace cp
