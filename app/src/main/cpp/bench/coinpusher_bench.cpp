// Banc du coin pusher : exécutable lancé sur la tablette par adb (pas dans l'APK).
// Lit le vrai niveau (level.txt, écrit par CoinPusherLevelDumpTest) et compare des réglages.
//
// Construction (PowerShell, depuis la racine du projet) :
//   cmake -S app/src/main/cpp/bench -B <dossier> -G Ninja -DCMAKE_TOOLCHAIN_FILE=<ndk>/build/cmake/android.toolchain.cmake
//         -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release
//   adb push <dossier>/coinpusher_bench level.txt /data/local/tmp/cpbench/
//   adb shell "cd /data/local/tmp/cpbench && ./coinpusher_bench level.txt [prefixe_reglage] [dump]"
//   tas de départ : ./coinpusher_bench level_<machine>.txt pile <allers-retours> <pas entre deux pièces> <plafond de pièces>
//
// Mesures :
//  - partie : 16 allers-retours, une pièce lâchée toutes les 0,4 s ; pièces gagnées par pièce lâchée,
//    par tranche de 4 allers-retours (la dernière tranche = régime établi) ;
//  - agitation : pousseur arrêté, vitesse moyenne des pièces et part encore éveillée (doit tendre vers 0) ;
//  - coût : millisecondes par pas (1/120 s).
// Avec « dump », les positions sont écrites dans pos_<reglage>_<n>.csv pour faire des vues de dessus/côté.

#include "../coinpusher_core.h"
#include <cstdio>
#include <cstring>
#include <cstdlib>
#include <chrono>
#include <string>
#include <fstream>
#include <sstream>
#include <map>

using namespace cp;

// board : zone de la planche vitrée (7 valeurs du monde) puis hauteur d'entrée et milieu de la fente.
// towers : tours de pièces empilées, 5 nombres par tour (x, pied, z, nombre de pièces, type).
struct LevelData { std::vector<float> params, boxes, pushers, coins, drop, board, towers; bool settle = false; };

static bool loadLevel(const char *path, LevelData &L) {
    std::ifstream in(path);
    if (!in) return false;
    std::string line;
    while (std::getline(in, line)) {
        std::istringstream ss(line);
        std::string tag; int n;
        ss >> tag >> n;
        std::vector<float> v((size_t) n);
        for (int i = 0; i < n; ++i) ss >> v[(size_t) i];
        if (tag == "params") { L.params = v; L.params.resize(12, 0.0f); }
        else if (tag == "board") L.board = v;
        else if (tag == "boxes") L.boxes = v;
        else if (tag == "pushers") L.pushers = v;
        else if (tag == "coins") L.coins = v;
        else if (tag == "towers") L.towers = v;
        else if (tag == "drop") L.drop = v;
        else if (tag == "settle") L.settle = !v.empty() && v[0] > 0;
    }
    return !L.params.empty();
}

// preset : réglage tout fait (params[11], applyPreset), -1 = celui du niveau. Dans « game », floorFriction ne change que
// la première boîte (le plateau du bas).
struct Config { const char *name; Tuning t; float floorFriction; float pusherFriction; float gravity = -1; float hz = 120;
                int preset = -1; };

/** Rebord des pousseurs lu dans le niveau (params 7 et 8), comme coinpusher_jni.cpp. */
static Tuning withLevel(Tuning t, const LevelData &L) {
    if (t.lipLength < 0) { t.lipLength = 0; return t; }   // -1 = sans rebord (comparaison)
    t.lipLength = L.params[7];
    t.lipAngle = L.params[8];
    return t;
}
static const float *boardOf(const LevelData &L) { return L.board.size() >= 9 ? L.board.data() : nullptr; }

/** Lâcher une pièce comme l'appli : dans la planche vitrée (sur la tranche) s'il y en a une, sinon sur le pousseur. */
template <class R>
static void dropCoin(World &w, const LevelData &L, R &rnd, int type) {
    const float hw = L.drop[2];
    if (const float *b = boardOf(L)) {
        float lim = b[1] - L.params[1] - 0.1f;
        float x = (rnd() * 2 - 1) * lim, roll = (rnd() - 0.5f) * 0.3f, s45 = 0.70710678f;
        w.addCoin(x, b[7], b[8], s45 * std::cos(roll), s45 * std::sin(roll), s45 * std::sin(roll), s45 * std::cos(roll),
                  (rnd() - 0.5f) * 0.8f, -1, 0, type, true);
        return;
    }
    float x = (rnd() * 2 - 1) * (hw - 0.6f);
    float a = rnd() * 6.2832f, tilt = (rnd() - 0.5f) * 0.5f, s = std::sin(tilt / 2);
    w.addCoin(x, L.drop[0], L.drop[1], std::cos(a) * s, 0, std::sin(a) * s, std::cos(tilt / 2), 0, -3, 0.4f, type, true);
}

/** Pièce du niveau (x, y, z, qx, qy, qz, qw, type). */
static void addLevelCoin(World &w, const float *c, bool awake) {
    w.addCoin(c[0], c[1], c[2], c[3], c[4], c[5], c[6], 0, 0, 0, (int) c[7], awake);
}

/** Tours de pièces du niveau ; rend chaque pièce posée et sa place de départ (banc : pièces restées en place). */
static std::vector<std::pair<BodyID, Vec3>> addLevelTowers(World &w, const LevelData &L) {
    std::vector<std::pair<BodyID, Vec3>> out;
    const BodyInterface &bi = w.system.GetBodyInterfaceNoLock();
    for (size_t i = 0; i + 5 <= L.towers.size(); i += 5) {
        size_t before = w.coins.size();
        w.addTower(L.towers[i], L.towers[i + 1], L.towers[i + 2], (int) L.towers[i + 3], (int) L.towers[i + 4]);
        for (size_t k = before; k < w.coins.size(); ++k) out.push_back({w.coins[k].id, Vec3(bi.GetPosition(w.coins[k].id))});
    }
    return out;
}

static void dump(World &w, const char *name, int n) {
    char file[128];
    std::snprintf(file, sizeof file, "pos_%c_%d.csv", name[0], n);
    FILE *f = std::fopen(file, "w");
    if (!f) return;
    const BodyInterface &bi = w.system.GetBodyInterfaceNoLock();
    std::fprintf(f, "pusher,%f\n", (w.pushers[0].base + w.pushers[0].offset).GetZ());
    for (auto &c : w.coins) {
        RVec3 p; Quat q; bi.GetPositionAndRotation(c.id, p, q);
        Vec3 up = q.RotateAxisY();
        std::fprintf(f, "%f,%f,%f,%f,%f,%f,%d\n", (float) p.GetX(), (float) p.GetY(), (float) p.GetZ(),
                     up.GetX(), up.GetY(), up.GetZ(), bi.IsActive(c.id) ? 1 : 0);
    }
    std::fclose(f);
}

static void run(const LevelData &L, const Config &cfg, bool dumping) {
    std::vector<float> boxes = L.boxes;
    if (cfg.floorFriction >= 0) for (size_t i = 0; i + 6 < boxes.size(); i += BOX_STRIDE) boxes[i + 6] = cfg.floorFriction;
    std::vector<float> pushers = L.pushers;
    if (cfg.pusherFriction >= 0) for (size_t i = 0; i + 13 < pushers.size(); i += 14) pushers[i + 13] = cfg.pusherFriction;
    std::vector<float> params = L.params;
    if (cfg.gravity > 0) params[0] = cfg.gravity;
    World w(boxes.data(), (int) boxes.size() / BOX_STRIDE, pushers.data(), (int) pushers.size() / 14, params.data(),
            withLevel(cfg.t, L), boardOf(L));
    for (size_t i = 0; i + 8 <= L.coins.size(); i += 8) {
        const float *c = &L.coins[i];
        addLevelCoin(w, c, true);
    }
    const float dt = 1.0f / 120.0f;
    const float period = L.pushers[10];
    auto t0 = std::chrono::steady_clock::now();
    int steps = 0;
    int won = 0, lost = 0;
    auto stepN = [&](int n) {
        for (int i = 0; i < n; ++i) {
            w.step(dt); ++steps;
            won += w.won; lost += w.lost; w.won = 0; w.lost = 0; w.wonTypes.clear();
        }
    };
    stepN(90);
    int settleOut = won + lost;
    size_t start = w.coins.size();
    if (dumping) dump(w, cfg.name, 0);

    uint32 rng = 12345;
    auto rnd = [&]() { rng = rng * 1664525u + 1013904223u; return (rng >> 8) / 16777216.0f; };
    const float dropY = L.drop[0], dropZ = L.drop[1], hw = L.drop[2];
    const int perCycle = (int) (period / dt);
    std::string slices;
    // Pendant la dernière tranche : part des pièces éveillées (tout ou rien = le tas dort en bloc),
    // pièces figées, et « tremblote » = vitesse de rotation des pièces éveillées qui n'avancent presque pas.
    const BodyInterface &bq = w.system.GetBodyInterfaceNoLock();
    std::string trace;
    long edgePlay = 0, rolling = 0, edgeSeen = 0;
    std::vector<std::pair<BodyID, Vec3>> pushStart;
    double bandMove[3] = {0, 0, 0}; long bandN[3] = {0, 0, 0};
    float lastPhase = 0;
    double actMin = 1, actMax = 0, actSum = 0, frozenSum = 0, wobble = 0; long wobbleN = 0; int allOrNothing = 0, playSamples = 0;
    for (int slice = 0; slice < 4; ++slice) {
        won = lost = 0;
        int dropped = 0;
        for (int i = 0; i < 4 * perCycle; ++i) {
            if (i % 48 == 0) {
                float x = (rnd() * 2 - 1) * (hw - 0.6f);
                float a = rnd() * 6.2832f, tilt = (rnd() - 0.5f) * 0.5f, s = std::sin(tilt / 2);
                w.addCoin(x, dropY, dropZ, std::cos(a) * s, 0, std::sin(a) * s, std::cos(tilt / 2), 0, -3, 0.4f, 0, true);
                dropped++;
            }
            stepN(1);
            if (slice == 3) {
                float ph = std::fmod(w.time, period) / period;
                if (ph < lastPhase) {               // début d'une poussée
                    pushStart.clear();
                    for (auto &c : w.coins) pushStart.push_back({c.id, Vec3(bq.GetPosition(c.id))});
                } else if (lastPhase < 0.5f && ph >= 0.5f && !pushStart.empty()) {   // fin de la poussée
                    for (auto &ps : pushStart) {
                        if (!bq.IsAdded(ps.first)) continue;
                        Vec3 a = ps.second;
                        if (a.GetY() > 0.9f) continue;   // sur le pousseur
                        float d = (Vec3(bq.GetPosition(ps.first)) - a).Length();
                        int k = a.GetZ() < 1.0f ? 0 : a.GetZ() < 3.5f ? 1 : 2;
                        bandMove[k] += d; bandN[k]++;
                    }
                }
                lastPhase = ph;
            }
            if (slice == 3 && i % 10 == 0 && !w.coins.empty()) {
                int act = 0;
                for (auto &c : w.coins) {
                    if (!bq.IsActive(c.id) || bq.GetMotionType(c.id) != EMotionType::Dynamic) continue;
                    act++;
                    if (bq.GetLinearVelocity(c.id).Length() < 0.3f) { wobble += bq.GetAngularVelocity(c.id).Length(); wobbleN++; }
                }
                double f = (double) act / w.coins.size();
                if (i % 30 == 0 && i < 2 * perCycle) {
                    float ph = std::fmod(w.time, period) / period;
                    trace += std::to_string((int) std::lround(100 * f)) + (ph < 0.5f ? "+ " : "- ");
                }
                actMin = std::min(actMin, f); actMax = std::max(actMax, f); actSum += f;
                if (f > 0.9 || f < 0.1) allOrNothing++;
                frozenSum += (double) w.frozenCount() / w.coins.size();
                for (auto &c : w.coins) {
                    float uy = std::fabs(bq.GetRotation(c.id).RotateAxisY().GetY());
                    if (uy < 0.5f) { edgePlay++; if (bq.GetLinearVelocity(c.id).Length() > 0.3f) rolling++; }
                    edgeSeen++;
                }
                playSamples++;
            }
        }
        char buf[64];
        std::snprintf(buf, sizeof buf, " %4.2f(-%d)", dropped ? (float) won / dropped : 0.f, lost);
        slices += buf;
        if (dumping) dump(w, cfg.name, slice + 1);
    }
    size_t end = w.coins.size();

    // Agitation : pousseur arrêté, 1 s pour se calmer puis 2 s de mesure.
    w.pushersFrozen = true;
    stepN(120);
    const BodyInterface &bi = w.system.GetBodyInterfaceNoLock();
    double vsum = 0, wsum = 0; long vn = 0; double awake = 0; int samples = 0;
    for (int s = 0; s < 240; ++s) {
        stepN(1);
        if (s % 10 == 0) {
            int act = 0;
            for (auto &c : w.coins) {
                vsum += bi.GetLinearVelocity(c.id).Length(); wsum += bi.GetAngularVelocity(c.id).Length(); vn++;
                if (bi.IsActive(c.id)) act++;
            }
            awake += w.coins.empty() ? 0 : (double) act / w.coins.size(); samples++;
        }
    }
    double ms = std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t0).count() / steps;
    int onEdge = 0, leaning = 0;
    for (auto &c : w.coins) {
        float uy = std::fabs(bi.GetRotation(c.id).RotateAxisY().GetY());
        if (uy < 0.5f) onEdge++; else if (uy < 0.87f) leaning++;
    }
    std::printf("%-28s en jeu, sur la tranche %4.1f%% dont qui roulent %4.1f%%\n", cfg.name,
                100.0 * edgePlay / std::max(1L, edgeSeen), 100.0 * rolling / std::max(1L, edgeSeen));
    std::printf("%-28s sur la tranche (>60 deg) %4.1f%%  penchees (30-60 deg) %4.1f%%\n", cfg.name,
                100.0 * onEdge / std::max<size_t>(1, w.coins.size()), 100.0 * leaning / std::max<size_t>(1, w.coins.size()));
    std::printf("%-28s en jeu : eveil moy %4.1f%% (min %4.1f max %4.1f, tout-ou-rien %4.1f%%) figees %4.1f%% tremblote %5.3f\n",
                cfg.name, 100 * actSum / std::max(1, playSamples), 100 * actMin, 100 * actMax,
                100.0 * allOrNothing / std::max(1, playSamples), 100 * frozenSum / std::max(1, playSamples),
                wobbleN ? wobble / wobbleN : 0.0);
    std::printf("%-28s deplacement par poussee : pres %5.3f  milieu %5.3f  bord %5.3f\n", cfg.name,
                bandN[0] ? bandMove[0] / bandN[0] : 0.0, bandN[1] ? bandMove[1] / bandN[1] : 0.0, bandN[2] ? bandMove[2] / bandN[2] : 0.0);
    std::printf("%-28s eveil %% toutes les 0,25 s (+ pousse, - recule) : %s\n", cfg.name, trace.c_str());
    std::printf("%-28s tassement -%d | gain/piece par tranche%s | pieces %zu -> %zu | agit v %5.3f w %5.3f eveil %5.1f%% | %4.2f ms/pas\n",
                cfg.name, settleOut, slices.c_str(), start, end,
                vn ? vsum / vn : 0.0, vn ? wsum / vn : 0.0, samples ? 100.0 * awake / samples : 0.0, ms);
    std::fflush(stdout);
}

// Fabrique un tas « joué » : beaucoup de pièces lâchées, puis repos avec le pousseur reculé (temps = 0 modulo
// la période, comme au lancement du jeu). Écrit pile.txt : x y z qx qy qz qw type par ligne.
static void buildPile(const LevelData &L, const Tuning &t, int cycles, int every, size_t maxCoins) {
    World w(L.boxes.data(), (int) L.boxes.size() / BOX_STRIDE, L.pushers.data(), (int) L.pushers.size() / 14, L.params.data(),
            withLevel(t, L), boardOf(L));
    for (size_t i = 0; i + 8 <= L.coins.size(); i += 8) {
        const float *c = &L.coins[i];
        addLevelCoin(w, c, true);
    }
    const float dt = 1.0f / 120.0f, period = L.pushers[10];
    uint32 rng = 777;
    auto rnd = [&]() { rng = rng * 1664525u + 1013904223u; return (rng >> 8) / 16777216.0f; };
    int n = (int) (cycles * period / dt);
    auto t0 = std::chrono::steady_clock::now();
    for (int i = 0; i < n; ++i) {
        if (i % every == 0 && w.coins.size() < maxCoins) {
            float r = rnd();
            dropCoin(w, L, rnd, r < 0.5f ? 0 : r < 0.8f ? 1 : 2);
        }
        w.step(dt);
    }
    // Encore deux allers-retours sans lâcher, puis arrêt pile au moment où le pousseur est reculé.
    int rest = (int) std::lround((2 * period + (period - std::fmod(w.time, period))) / dt);
    for (int i = 0; i < rest; ++i) w.step(dt);
    // Coût en jeu : pas moyen sur un aller-retour, pousseur en marche, avec le tas final.
    auto t1 = std::chrono::steady_clock::now();
    int perCycle = (int) (period / dt);
    for (int i = 0; i < perCycle; ++i) w.step(dt);
    double msPlay = std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t1).count() / perCycle;
    double msBuild = std::chrono::duration<double, std::milli>(t1 - t0).count() / (n + rest);
    std::printf("cout : %.2f ms/pas pendant la fabrication, %.2f ms/pas avec le tas final (%d figees)\n",
                msBuild, msPlay, w.frozenCount());
    w.pushersFrozen = true;
    for (int i = 0; i < 240; ++i) w.step(dt);
    FILE *f = std::fopen("pile.txt", "w");
    const BodyInterface &bi = w.system.GetBodyInterfaceNoLock();
    int awake = 0;
    for (auto &c : w.coins) {
        RVec3 p; Quat q; bi.GetPositionAndRotation(c.id, p, q);
        if (bi.IsActive(c.id)) awake++;
        std::fprintf(f, "%.4f %.4f %.4f %.5f %.5f %.5f %.5f %d\n", (float) p.GetX(), (float) p.GetY(), (float) p.GetZ(),
                     q.GetX(), q.GetY(), q.GetZ(), q.GetW(), c.type);
    }
    std::fclose(f);
    std::printf("pile : %zu pieces, %d encore eveillees, temps %.3f (periode %.2f)\n", w.coins.size(), awake, w.time, period);
    dump(w, "pile", 0);
}

// Tours de pièces séparées (vraies piles) : tiennent-elles debout, tremblent-elles, et que fait le pousseur quand il
// frotte la base ? A loin du pousseur (repos), B touchée en bout de course, C en plein dans la course, D éveillée au
// repos, E cognée à mi-hauteur et F cognée au pied par une pièce lancée à 12 u/s (à 0,5 s, tours déjà figées ; à 3 u/s, rien ne bouge, comme en vrai).
// Tremblement : pour deux pièces voisines encore l'une sur l'autre, à-coup de leur écart d'une image (1/60 s) à
// l'autre (différence seconde, en millièmes d'unité) ; une pile qui glisse ou bascule d'un bloc n'en a presque pas.
// n >= 20 : jetons (comme la tour du milieu de la table Tours), sinon pièces.
static void towers(const LevelData &L, const Config &cfg, int n) {
    std::vector<float> params = L.params;
    if (cfg.gravity > 0) params[0] = cfg.gravity;
    World w(L.boxes.data(), (int) L.boxes.size() / BOX_STRIDE, L.pushers.data(), (int) L.pushers.size() / 14, params.data(),
            withLevel(cfg.t, L), boardOf(L));
    const int type = n >= 20 ? CHIP_TYPE : 0;
    const float r = L.params[1] * (type == CHIP_TYPE ? CHIP_RADIUS_SCALE : 1.0f);
    const float hh = L.params[2] * (type == CHIP_TYPE ? CHIP_HEIGHT_SCALE : 1.0f), step = 2 * hh * 1.0005f;
    const float pf = L.pushers[2] + L.pushers[5];          // avant du pousseur reculé
    const float stroke = L.pushers[9];
    const float zr = pf + stroke + 4.0f, zh = pf + stroke + 7.0f;
    struct T {
        const char *name; float x, z; int hit; std::vector<BodyID> ids;
        std::vector<Vec3> rel1, rel2; double jit = 0; long jitN = 0; float jitMax = 0;
    };
    std::vector<T> ts = {
        {"A repos", -6.0f, zr, -1, {}},
        {"B bout de course", 0.0f, pf + stroke + r - 0.25f, -1, {}},
        {"C dans la course", 6.0f, pf + stroke * 0.5f + r, -1, {}},
        {"D repos eveillee", 2.5f, zr, -1, {}},
        {"E cognee au milieu", -3.0f, zh, n / 2, {}},
        {"F cognee au pied", 3.0f, zh, 0, {}},
    };
    for (auto &t : ts) {
        size_t before = w.coins.size();
        if (t.name[0] == 'D') {
            for (int k = 0; k < n; ++k) w.addCoin(t.x, 0.001f + hh + k * step, t.z, 0, 0, 0, 1, 0, 0, 0, type, true);
        } else w.addTower(t.x, 0.001f, t.z, n, type);
        for (size_t k = before; k < w.coins.size(); ++k) t.ids.push_back(w.coins[k].id);
        t.rel1.assign(t.ids.size(), Vec3(0, -1000, 0));
        t.rel2 = t.rel1;
    }
    const float dt = 1.0f / cfg.hz, period = L.pushers[10];
    const int steps = (int) (3 * period / dt), frameSteps = std::max(1, (int) std::lround(cfg.hz / 60.0f));
    const int shotStep = (int) std::lround(0.5f / dt);
    const BodyInterface &bi = w.system.GetBodyInterfaceNoLock();
    auto t0 = std::chrono::steady_clock::now();
    int maxCarried = 0, maxFrozen = 0;
    for (int i = 0; i < steps; ++i) {
        if (i == shotStep)
            for (auto &t : ts)
                if (t.hit >= 0) w.addCoin(t.x - 2 * r - 0.05f, 0.001f + hh + t.hit * step, t.z, 0, 0, 0, 1, 12.0f, 0, 0, type, true);
        w.step(dt);
        maxCarried = std::max(maxCarried, w.carriedCount()); maxFrozen = std::max(maxFrozen, w.frozenCount());
        if ((i + 1) % frameSteps != 0) continue;
        for (auto &t : ts) {
            for (size_t k = 0; k + 1 < t.ids.size(); ++k) {
                Vec3 rel(0, -1000, 0);
                if (bi.IsAdded(t.ids[k]) && bi.IsAdded(t.ids[k + 1])) {
                    Vec3 d = Vec3(bi.GetPosition(t.ids[k + 1])) - Vec3(bi.GetPosition(t.ids[k]));
                    if (std::hypot(d.GetX(), d.GetZ()) < 0.5f * r && d.GetY() > hh && d.GetY() < 3 * hh) rel = d;
                }
                if (rel.GetY() > -999 && t.rel1[k].GetY() > -999 && t.rel2[k].GetY() > -999) {
                    float j = (rel - 2 * t.rel1[k] + t.rel2[k]).Length();
                    t.jit += j; t.jitN++; t.jitMax = std::max(t.jitMax, j);
                }
                t.rel2[k] = t.rel1[k]; t.rel1[k] = rel;
            }
        }
    }
    double ms = std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t0).count() / steps;
    std::printf("%-24s n=%d %s  %.2f ms/pas (%.0f ms par seconde de jeu), portees au plus %d, figees au plus %d\n",
                cfg.name, n, type == CHIP_TYPE ? "jetons" : "pieces", ms, ms * cfg.hz, maxCarried, maxFrozen);
    for (auto &t : ts) {
        // Pièces encore sur la machine, triées par hauteur.
        std::vector<Vec3> p;
        for (BodyID id : t.ids) if (bi.IsAdded(id)) p.push_back(Vec3(bi.GetPosition(id)));
        if (p.empty()) { std::printf("   %-20s toutes tombees\n", t.name); continue; }
        std::sort(p.begin(), p.end(), [](Vec3 a, Vec3 b) { return a.GetY() < b.GetY(); });
        Vec3 base = p.front(), top = p.back();
        float ax = 0, az = 0;
        for (auto &v : p) { ax += v.GetX(); az += v.GetZ(); }
        ax /= p.size(); az /= p.size();
        int aligned = 0, stacked = 0;
        float spread = 0;
        for (auto &v : p) {
            if (std::hypot(v.GetX() - ax, v.GetZ() - az) < r * 0.6f) aligned++;
            spread = std::max(spread, std::hypot(v.GetX() - t.x, v.GetZ() - t.z));
        }
        for (size_t k = 0; k + 1 < t.ids.size(); ++k) if (t.rel1[k].GetY() > -999) stacked++;
        float height = top.GetY() + hh;
        float dxz = std::hypot(base.GetX() - t.x, base.GetZ() - t.z);
        float skew = std::hypot(top.GetX() - base.GetX(), top.GetZ() - base.GetZ());
        std::printf("   %-20s restent %2zu alignees %2d empilees %2d/%d  hauteur %5.2f/%5.2f  base deplacee %5.2f  haut-bas %5.2f"
                    "  eparpillees jusqu'a %5.2f | tremblement moyen %5.2f max %6.2f\n",
                    t.name, p.size(), aligned, stacked, n - 1, height, n * step, dxz, skew, spread,
                    t.jitN ? 1000.0 * t.jit / t.jitN : 0.0, 1000.0f * t.jitMax);
    }
    std::fflush(stdout);
}

// Partie réelle : départ du jeu (level_game_<machine>.txt = tas + tours, tout endormi), une pièce lâchée
// dans la fente toutes les 0,5 s comme un joueur. Mesures : pièces éjectées (vitesse bornée), pièces dans
// la fente (bouchon), pièces éveillées mais lentes (qui tremblent sans jamais se figer), gains, coût.
static void game(const LevelData &L, const Config &cfg, int cycles) {
    std::vector<float> boxes = L.boxes, pushersV = L.pushers, params = L.params;
    if (cfg.floorFriction >= 0 && boxes.size() > 6) boxes[6] = cfg.floorFriction;
    if (cfg.pusherFriction >= 0) for (size_t i = 0; i + 13 < pushersV.size(); i += 14) pushersV[i + 13] = cfg.pusherFriction;
    if (cfg.gravity > 0) params[0] = cfg.gravity;
    if (cfg.preset >= 0) params[11] = (float) cfg.preset;
    World w(boxes.data(), (int) boxes.size() / BOX_STRIDE, pushersV.data(), (int) pushersV.size() / 14, params.data(),
            withLevel(cfg.t, L), boardOf(L));
    for (size_t i = 0; i + 8 <= L.coins.size(); i += 8) {
        const float *c = &L.coins[i];
        addLevelCoin(w, c, L.settle);
    }
    auto towerCoins = addLevelTowers(w, L);
    // Pas de la physique du réglage (120 par défaut) ; lâchers, relevés et sauts comptés en temps, pas en pas.
    const float dt = 1.0f / cfg.hz, period = L.pushers[10];
    const int dropEvery = (int) std::lround(0.5f / dt), sampleEvery = (int) std::lround(0.25f / dt);
    const int frameSteps = std::max(1, (int) std::lround(cfg.hz / 60.0f));   // pas par image affichée (60 i/s)
    if (L.settle) {
        // Tas en vrac : tassement avant la partie, comme CoinPusherSim.createWorld.
        size_t n0 = w.coins.size();
        auto s0 = std::chrono::steady_clock::now();
        int n = w.settle(dt, (int) (5.0f * cfg.hz));
        double ms = std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - s0).count();
        std::printf("%-24s tas en vrac : %zu pieces, tasse en %d pas (%.0f ms), %zu restent, %d figees\n",
                    cfg.name, n0, n, ms, w.coins.size(), w.frozenCount());
    }
    const float *b = boardOf(L);
    uint32 rng = 4242;
    auto rnd = [&]() { rng = rng * 1664525u + 1013904223u; return (rng >> 8) / 16777216.0f; };
    const int steps = (int) (cycles * period / dt);
    if (!towerCoins.empty()) std::printf("%-24s %zu tours, %zu pieces de tour au depart\n", cfg.name, L.towers.size() / 5, towerCoins.size());
    long won = 0, lost = 0, slowAwake = 0, samples = 0, freeSum = 0, carriedSum = 0;
    long onEdge = 0, onEdgeStill = 0, coinSamples = 0;   // pièces sur la tranche (> 60 deg), dont immobiles
    // Pièces libres en mouvement : sur un dessus (dont : portables ici, immobiles par rapport au pousseur),
    // près d'un pousseur (devant), ailleurs.
    long onDeck = 0, deckEligible = 0, deckStill = 0, nearFront = 0, elsewhere = 0;
    // Sauts visibles : pièce (hors fente) qui monte de plus de 0,08 d'une image à la suivante (1/60 s ; la vitesse
    // bornée à 4 u/s n'en donne que 0,067) ou qui se déplace de plus de 0,3 de côté (borne 12 u/s : 0,2) ;
    // classés par dernier réveil (moins de 0,5 s avant). Mesuré par image pour comparer 60 et 120 pas/s.
    std::vector<Vec3> prevPos;
    long jumps[8] = {0}, jumpsLate = 0, teleports = 0;
    long jumpWhere[4] = {0};
    long deckWhy[8] = {0}, deckLate = 0;   // sur un dessus, devant un pousseur, plateau, côtés (au-delà des bords du pousseur)
    float edgeX = 0;
    for (auto &pp : w.pushers) edgeX = std::max(edgeX, pp.half.GetX());
    float jumpMax = 0;
    static const char *whyName[8] = {"autre", "demi-tour", "mur/bord", "bousculee portee", "bousculee figee",
                                     "pousseur proche", "filet", "pile"};
    int boardMax = 0, boardEnd = 0, dropped = 0;
    // Par quart de partie : gagnées, pièces sur la machine à la fin du quart, ms par pas.
    std::string quarters;
    long qWon = 0; auto qT = std::chrono::steady_clock::now();
    auto t0 = std::chrono::steady_clock::now();
    const BodyInterface &bi = w.system.GetBodyInterfaceNoLock();
    // Pièces de tour encore à leur place de départ (à 0,2 près).
    auto inPlace = [&]() {
        int k = 0;
        for (auto &tc : towerCoins) if (bi.IsAdded(tc.first) && (Vec3(bi.GetPosition(tc.first)) - tc.second).Length() < 0.2f) k++;
        return k;
    };
    for (int i = 0; i < steps; ++i) {
        if (i % dropEvery == 0) { dropCoin(w, L, rnd, (int) (rnd() * 3)); dropped++; }
        w.step(dt);
        for (auto &c : w.coins) {
            if ((i + 1) % frameSteps != 0) break;
            size_t k = c.id.GetIndex();
            if (prevPos.size() <= k) prevPos.resize(k + 1, Vec3(0, -1000, 0));
            Vec3 p = Vec3(bi.GetPosition(c.id)), q = prevPos[k];
            prevPos[k] = p;
            if (q.GetY() < -999 || c.inBoard) continue;
            float up = p.GetY() - q.GetY(), side = std::hypot(p.GetX() - q.GetX(), p.GetZ() - q.GetZ());
            if (up <= 0.08f && side <= 0.3f) continue;
            if (side > 0.3f) teleports++;
            {
                int where = std::fabs(p.GetX()) > edgeX ? 3 : 2;
                for (auto &pp : w.pushers) {
                    Vec3 d = p - (pp.base + pp.offset);
                    if (d.GetY() > pp.half.GetY() && std::fabs(d.GetX()) < pp.half.GetX() && std::fabs(d.GetZ()) < pp.half.GetZ()) { where = 0; break; }
                    if (w.nearPusher(pp, RVec3(p))) where = 1;
                }
                jumpWhere[where]++;
                if (where == 0) {
                    float since2 = k < w.wokeAt.size() ? w.time - w.wokeAt[k] : 999.0f;
                    int why = k < w.wokeWhy.size() ? w.wokeWhy[k] : 7;
                    if (since2 > 0.5f) deckLate++; else deckWhy[std::min(7, why)]++;
                }
            }
            jumpMax = std::max(jumpMax, up);
            float since = k < w.wokeAt.size() ? w.time - w.wokeAt[k] : 999.0f;
            if (since > 0.5f) jumpsLate++;
            else jumps[std::min<int>(7, k < w.wokeWhy.size() ? w.wokeWhy[k] : 7)]++;
        }
        won += w.won; lost += w.lost; qWon += w.won; w.won = 0; w.lost = 0; w.wonTypes.clear();
        if ((i + 1) % (steps / 4) == 0) {
            auto now = std::chrono::steady_clock::now();
            char q[64];
            std::snprintf(q, sizeof q, " [%ld gagnees, %zu pieces, %d de tour en place, %.0f ms/s]", qWon, w.coins.size(), inPlace(),
                          std::chrono::duration<double, std::milli>(now - qT).count() / (steps / 4) * cfg.hz);
            quarters += q; qWon = 0; qT = now;
        }
        if (i % sampleEvery == 0) {
            int inBoard = 0;
            for (auto &c : w.coins) {
                RVec3 p = bi.GetPosition(c.id);
                if (b && p.GetZ() > b[4] && p.GetZ() < b[5] && p.GetY() > b[2]) inBoard++;
                if (bi.GetMotionType(c.id) == EMotionType::Dynamic && bi.IsActive(c.id)
                    && bi.GetLinearVelocity(c.id).Length() < 0.3f && !c.inBoard) slowAwake++;
            }
            samples++;
            freeSum += w.freeActiveCount(); carriedSum += w.carriedCount();
            for (auto &c : w.coins) {
                if (c.inBoard) continue;
                coinSamples++;
                if (std::fabs(bi.GetRotation(c.id).RotateAxisY().GetY()) < 0.5f) {
                    onEdge++;
                    if (bi.GetMotionType(c.id) == EMotionType::Kinematic) onEdgeStill++;
                }
            }
            for (auto &c : w.coins) {
                if (bi.GetMotionType(c.id) != EMotionType::Dynamic || !bi.IsActive(c.id) || c.inBoard) continue;
                RVec3 pos = bi.GetPosition(c.id);
                int deck = -1;
                for (size_t k = 0; k < w.pushers.size(); ++k) {
                    const Pusher &p = w.pushers[k];
                    Vec3 d = Vec3(pos) - (p.base + p.offset);
                    if (d.GetY() > p.half.GetY() && d.GetY() < p.half.GetY() + 2.0f
                        && std::fabs(d.GetX()) < p.half.GetX() && std::fabs(d.GetZ()) < p.half.GetZ()) { deck = (int) k; break; }
                }
                if (deck >= 0) {
                    onDeck++;
                    if (w.carryDeck(pos) >= 0) {
                        deckEligible++;
                        if ((bi.GetLinearVelocity(c.id) - w.pushers[(size_t) deck].vel).Length() < 0.15f) deckStill++;
                    }
                } else {
                    bool nf = false;
                    for (auto &p : w.pushers) if (w.nearPusher(p, pos)) { nf = true; break; }
                    if (nf) nearFront++; else elsewhere++;
                }
            }
            boardMax = std::max(boardMax, inBoard);
            boardEnd = inBoard;
        }
    }
    double ms = std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t0).count() / steps;
    std::printf("%-24s lachees %3d gagnees %3ld perdues %3ld | ejections %5ld | fente max %2d fin %2d | lentes eveillees %5.1f | %5.2f ms/pas =%4.0f ms par seconde de jeu | pieces %zu\n",
                cfg.name, dropped, won, lost, w.clamped, boardMax, boardEnd,
                samples ? (double) slowAwake / samples : 0.0, ms, ms * cfg.hz, w.coins.size());
    std::printf("   par quart :%s\n", quarters.c_str());
    if (coinSamples) std::printf("   sur la tranche (> 60 deg) : %.2f%% des pieces, figees ainsi %.2f%%\n",
                                 100.0 * onEdge / coinSamples, 100.0 * onEdgeStill / coinSamples);
    std::printf("   en moyenne : %.1f pieces libres en mouvement, %.1f portees\n",
                samples ? (double) freeSum / samples : 0.0, samples ? (double) carriedSum / samples : 0.0);
    if (samples) std::printf("   libres : sur un dessus %.1f (portables ici %.1f, dont immobiles %.1f), devant un pousseur %.1f, ailleurs %.1f\n",
                             (double) onDeck / samples, (double) deckEligible / samples, (double) deckStill / samples,
                             (double) nearFront / samples, (double) elsewhere / samples);
    std::printf("   ejections : fente %ld, pres d'un pousseur %ld | montee %ld (max %.1f) cote %ld (max %.1f)\n",
                w.clampBoard, w.clampPusher, w.clampUp, w.clampMaxUp, w.clampSide, w.clampMaxSide);
    std::printf("   sauts (images ou une piece monte > 0,08 ou glisse > 0,3) : %ld sans reveil recent, %ld deplacements de cote, montee max %.2f\n",
                jumpsLate, teleports, jumpMax);
    std::printf("     ou : sur un dessus %ld, devant un pousseur %ld, plateau %ld, cotes %ld\n",
                jumpWhere[0], jumpWhere[1], jumpWhere[2], jumpWhere[3]);
    std::printf("     sur un dessus, par reveil : %ld sans reveil recent |", deckLate);
    for (int k = 0; k < 8; ++k) if (deckWhy[k]) std::printf(" %s %ld,", whyName[k], deckWhy[k]);
    std::printf("\n");
    std::printf("     apres reveil :");
    for (int k = 0; k < 8; ++k) if (jumps[k]) std::printf(" %s %ld,", whyName[k], jumps[k]);
    std::printf("\n");
    for (auto &e : w.ejections)
        std::printf("     t %6.2f  pos %6.2f %5.2f %6.2f  v %6.1f %6.1f %6.1f  reveil il y a %6.2f s  figees voisines %d\n",
                    e.t, e.x, e.y, e.z, e.vx, e.vy, e.vz, e.sinceWake, e.kinematicNear);
    std::fflush(stdout);
}

// Table au repos (04/12, ~220 pièces jamais endormies dans le journal de la tablette) : départ réel, aucune pièce lâchée,
// toutes les 5 s : pièces libres (dynamiques éveillées) par endroit, lentes ou pas, penchées, dernier réveil.
/**
 * Départ (04/12) : rien ne doit bouger tant que le joueur ne lâche pas de pièce. Tasse le tas comme l'appli, puis fait
 * tourner les pousseurs « cycles » allers-retours entiers sans rien lâcher : pièces tombées, pièces déplacées (une pièce
 * portée revient à sa place au bout d'un tour entier), et les plus déplacées (position de départ).
 */
static void startCheck(const LevelData &L, const Config &cfg, int cycles) {
    World w(L.boxes.data(), (int) L.boxes.size() / BOX_STRIDE, L.pushers.data(), (int) L.pushers.size() / 14, L.params.data(),
            withLevel(cfg.t, L), boardOf(L));
    for (size_t i = 0; i + 8 <= L.coins.size(); i += 8) addLevelCoin(w, &L.coins[i], L.settle);
    addLevelTowers(w, L);
    const float dt = 1.0f / cfg.hz;
    if (L.settle) w.settle(dt, (int) (5.0f * cfg.hz));
    const BodyInterface &bi = w.system.GetBodyInterfaceNoLock();
    std::map<uint32, Vec3> p0;
    for (auto &c : w.coins) p0[c.id.GetIndexAndSequenceNumber()] = Vec3(bi.GetPosition(c.id));
    const size_t n0 = w.coins.size();
    const int steps = (int) std::lround(cycles * L.pushers[10] / dt);
    int won = 0, lost = 0;
    for (int i = 0; i < steps; ++i) { w.step(dt); won += w.won; lost += w.lost; w.won = 0; w.lost = 0; w.wonTypes.clear(); }
    int m01 = 0, m05 = 0;
    std::vector<std::pair<float, Vec3>> top;
    for (auto &c : w.coins) {
        auto it = p0.find(c.id.GetIndexAndSequenceNumber());
        if (it == p0.end()) continue;
        float d = (Vec3(bi.GetPosition(c.id)) - it->second).Length();
        if (d > 0.1f) m01++;
        if (d > 0.5f) m05++;
        if (d > 0.1f) top.push_back({d, it->second});
    }
    std::sort(top.begin(), top.end(), [](auto &a, auto &b) { return a.first > b.first; });
    std::printf("%-24s %zu pieces, %d tours : tombees %d (gagnees %d), deplacees > 0,1 : %d, > 0,5 : %d | pousseur 1 : avant z %.2f, course %.2f\n",
                cfg.name, n0, cycles, won + lost, won, m01, m05, L.pushers[2] + L.pushers[5], L.pushers[9]);
    for (size_t k = 0; k < top.size() && k < 8; ++k)
        std::printf("      %.2f depuis x %.2f y %.2f z %.2f\n", top[k].first, top[k].second.GetX(), top[k].second.GetY(), top[k].second.GetZ());
    // Pièces tombées : d'où elles partaient.
    std::map<uint32, bool> still;
    for (auto &c : w.coins) still[c.id.GetIndexAndSequenceNumber()] = true;
    int shown = 0;
    for (auto &e : p0)
        if (!still.count(e.first) && shown++ < 8)
            std::printf("      tombee, partie de x %.2f y %.2f z %.2f\n", e.second.GetX(), e.second.GetY(), e.second.GetZ());
}

static void idle(const LevelData &L, const Config &cfg, int seconds) {
    std::vector<float> boxes = L.boxes, pushersV = L.pushers, params = L.params;
    if (cfg.floorFriction >= 0 && boxes.size() > 6) boxes[6] = cfg.floorFriction;
    if (cfg.pusherFriction >= 0) for (size_t i = 0; i + 13 < pushersV.size(); i += 14) pushersV[i + 13] = cfg.pusherFriction;
    if (cfg.gravity > 0) params[0] = cfg.gravity;
    if (cfg.preset >= 0) params[11] = (float) cfg.preset;
    World w(boxes.data(), (int) boxes.size() / BOX_STRIDE, pushersV.data(), (int) pushersV.size() / 14, params.data(),
            withLevel(cfg.t, L), boardOf(L));
    for (size_t i = 0; i + 8 <= L.coins.size(); i += 8) addLevelCoin(w, &L.coins[i], L.settle);
    addLevelTowers(w, L);
    const float dt = 1.0f / cfg.hz;
    if (L.settle) {
        int n = w.settle(dt, (int) (5.0f * cfg.hz));
        std::printf("%-24s tasse en %d pas, %zu pieces, %d figees, %d libres\n", cfg.name, n, w.coins.size(), w.frozenCount(), w.freeActiveCount());
    }
    const BodyInterface &bi = w.system.GetBodyInterfaceNoLock();
    static const char *whyName[8] = {"autre", "demi-tour", "mur/bord", "bousc.portee", "bousc.figee", "pousseur", "filet", "pile"};
    const int every = (int) std::lround(cfg.hz * L.pushers[10] / 4.0f);   // quatre relevés par aller-retour
    double ms = 0;
    for (int i = 1; i <= seconds * (int) cfg.hz; ++i) {
        auto t0 = std::chrono::steady_clock::now();
        w.step(dt);
        ms += std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t0).count();
        if (i % every) continue;
        int free = 0, deck = 0, deckHigh = 0, near = 0, other = 0, slow = 0, tilted = 0, chips = 0;
        long why[8] = {0};
        int rHigh = 0, rSide = 0, rFront = 0, rWall = 0, rOk = 0;   // pièces libres sur un dessus : pourquoi pas portées
        double vsum = 0;
        for (auto &c : w.coins) {
            if (bi.GetMotionType(c.id) != EMotionType::Dynamic || !bi.IsActive(c.id)) continue;
            free++;
            RVec3 pos = bi.GetPosition(c.id);
            float v = bi.GetLinearVelocity(c.id).Length();
            vsum += v;
            if (isChip(c.type)) chips++;
            if (std::fabs(bi.GetRotation(c.id).RotateAxisY().GetY()) < 0.866f) tilted++;
            bool onDeck = false, nearP = false;
            for (auto &p : w.pushers) {
                Vec3 d = Vec3(pos) - (p.base + p.offset);
                if (d.GetY() > p.half.GetY() && std::fabs(d.GetX()) < p.half.GetX() && std::fabs(d.GetZ()) < p.half.GetZ()) {
                    onDeck = true;
                    if (d.GetY() > p.half.GetY() + w.tuning.carryMaxHeight) deckHigh++;
                    // vitesse par rapport au pousseur
                    if ((bi.GetLinearVelocity(c.id) - p.vel).Length() < w.tuning.freezeVelocity) slow++;
                    if (d.GetY() > p.half.GetY() + w.tuning.carryMaxHeight) rHigh++;
                    else if (std::fabs(d.GetX()) > p.half.GetX() - 0.3f * w.radius) rSide++;
                    else if ((float) pos.GetZ() + w.radius > (p.base + p.offset).GetZ() + p.half.GetZ() - w.tuning.carryEdgeMargin) rFront++;
                    else if (w.carryDeck(pos) < 0) rWall++;
                    else rOk++;
                }
                if (w.nearPusher(p, pos)) nearP = true;
            }
            if (onDeck) deck++; else if (nearP) near++; else { other++; if (v < w.tuning.freezeVelocity) slow++; }
            size_t k = c.id.GetIndex();
            why[std::min<int>(7, k < w.wokeWhy.size() ? w.wokeWhy[k] : 0)]++;
        }
        std::printf("t %3.0f s | %d pieces, %d figees, %d portees, %d libres (jetons %d) : dessus %d (dont > %.1f au-dessus %d), "
                    "pres du pousseur %d, ailleurs %d | lentes %d, penchees > 30 deg %d, vitesse moy %.2f | %.2f ms/pas | reveil :",
                    w.time, (int) w.coins.size(), w.frozenCount(), w.carriedCount(), free, chips, deck, w.tuning.carryMaxHeight, deckHigh,
                    near, other, slow, tilted, free ? vsum / free : 0.0, ms / every);
        for (int k = 0; k < 8; ++k) if (why[k]) std::printf(" %s %ld", whyName[k], why[k]);
        for (auto &q : w.listener.wakeSamples)
            std::printf("\n   portee (%5.2f %5.2f %5.2f) v (%5.2f %5.2f %5.2f) | autre (%5.2f %5.2f %5.2f) v (%5.2f %5.2f %5.2f) piece %.0f | normale (%4.2f %4.2f %4.2f) enfonce %.3f",
                        q[0], q[1], q[2], q[6], q[7], q[8], q[3], q[4], q[5], q[9], q[10], q[11], q[16], q[12], q[13], q[14], q[15]);
        w.listener.wakeSamples.clear();
        { long *k = w.listener.wakeKinds; std::printf("\n        reveils (figee / portee) : posee sur une qui bouge %ld / %ld, qui arrive %ld / %ld, pressee %ld / %ld",
                      k[0], k[3], k[1], k[4], k[2], k[5]); for (int j = 0; j < 6; ++j) k[j] = 0; }
        std::printf("\n        pas portees : trop haut %d, bord de cote %d, bord avant %d, mur %d, portables %d | phase %.2f\n",
                    rHigh, rSide, rFront, rWall, rOk, std::fmod(w.time / w.pushers[0].period + w.pushers[0].phase, 1.0f));
        ms = 0;
    }
    std::fflush(stdout);
}

// Charge : ajoute au départ réel des couches en nid d'abeille sur les plateaux (de la couche 2 vers le haut,
// un peu en retrait du bord à chaque couche) jusqu'à n pièces. Les tours existantes sont gardées.
static void fillTo(LevelData &L, size_t n) {
    const float r = L.params[1], hh = L.params[2];
    struct Tier { float floorY, xmin, xmax, front; };
    std::vector<Tier> tiers;
    for (size_t i = 0; i + 14 <= L.pushers.size(); i += 14) {
        const float *f = &L.pushers[i];
        float floorY = f[1] - f[4] - 0.003f;
        Tier *t = nullptr;
        for (auto &o : tiers) if (std::fabs(o.floorY - floorY) < 0.05f) t = &o;
        if (!t) { tiers.push_back({floorY, 1e9f, -1e9f, f[2] + f[5]}); t = &tiers.back(); }
        t->xmin = std::min(t->xmin, f[0] - f[3]);
        t->xmax = std::max(t->xmax, f[0] + f[3]);
    }
    std::sort(tiers.begin(), tiers.end(), [](const Tier &a, const Tier &b) { return a.floorY < b.floorY; });
    uint32 rng = 777;
    auto rnd = [&]() { rng = rng * 1664525u + 1013904223u; return (rng >> 8) / 16777216.0f; };
    const size_t start = L.coins.size() / 8;
    auto isTower = [&](float x, float z, float floorY) {
        for (size_t i = 0; i < start * 8; i += 8) {
            const float *c = &L.coins[i];
            if (c[1] > floorY + 0.5f && std::hypot(c[0] - x, c[2] - z) < 2 * r + 0.05f) return true;
        }
        return false;
    };
    const float pitch = 2 * r + 0.03f, dz = pitch * 0.866f, thick = 2 * hh + 0.02f;
    for (int level = 2; L.coins.size() / 8 < n && level < 80; ++level) {
        for (size_t ti = 0; ti < tiers.size() && L.coins.size() / 8 < n; ++ti) {
            const Tier &t = tiers[ti];
            float edge = ti == 0 ? L.params[3] : tiers[ti - 1].front - 3.5f;
            float hw = 0.5f * (t.xmax - t.xmin) + 0.04f, cx = 0.5f * (t.xmax + t.xmin);
            float z0 = t.front + r + 0.1f, z1 = edge - r - 0.25f * (level - 1);
            float xOff = level % 2 ? pitch / 2 : 0, zOff = level % 2 ? dz / 3 : 0;
            int row = 0;
            for (float z = z0 + zOff; z <= z1 && L.coins.size() / 8 < n; z += dz, ++row) {
                for (float x = cx - hw + r + 0.05f + xOff + (row % 2 ? pitch / 2 : 0); x <= cx + hw - r - 0.05f; x += pitch) {
                    if (L.coins.size() / 8 >= n) break;
                    if (rnd() > 0.92f || isTower(x, z, t.floorY)) continue;
                    float c[8] = {x + (rnd() - 0.5f) * 0.02f, t.floorY + hh + 0.001f + level * (thick - 0.018f), z, 0, 0, 0, 1,
                                  (float) (int) (rnd() * 3)};
                    L.coins.insert(L.coins.end(), c, c + 8);
                }
            }
        }
    }
}

// Coût d'une machine chargée : départ réel rempli jusqu'à n pièces, une pièce lâchée toutes les 0,5 s.
// Mesures : ms par pas (moyenne, 95e centile, pire), part dans Jolt, pièces éveillées (non figées), éjections.
static void load(const LevelData &L, const Config &cfg, int cycles) {
    World w(L.boxes.data(), (int) L.boxes.size() / BOX_STRIDE, L.pushers.data(), (int) L.pushers.size() / 14, L.params.data(),
            withLevel(cfg.t, L), boardOf(L));
    for (size_t i = 0; i + 8 <= L.coins.size(); i += 8) {
        const float *c = &L.coins[i];
        addLevelCoin(w, c, false);
    }
    const size_t n0 = w.coins.size();
    const float dt = 1.0f / cfg.hz, period = L.pushers[10];
    uint32 rng = 4242;
    auto rnd = [&]() { rng = rng * 1664525u + 1013904223u; return (rng >> 8) / 16777216.0f; };
    // Mise en place (1 aller-retour) hors mesure.
    const int warm = (int) (period / dt);
    dump(w, cfg.name, 0);
    for (int i = 0; i < warm; ++i) w.step(dt);
    w.updateMs = w.otherMs = 0; w.clamped = 0;
    const int steps = (int) (cycles * period / dt);
    std::vector<double> each; each.reserve((size_t) steps);
    long dyn = 0, active = 0, onPusher = 0, inBoard = 0, fast = 0; long won = 0, lost = 0;
    const BodyInterface &bi = w.system.GetBodyInterfaceNoLock();
    for (int i = 0; i < steps; ++i) {
        if (i % (int) (cfg.hz / 2) == 0) dropCoin(w, L, rnd, (int) (rnd() * 3));
        auto t0 = std::chrono::steady_clock::now();
        w.step(dt);
        each.push_back(std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t0).count());
        won += w.won; lost += w.lost; w.won = 0; w.lost = 0; w.wonTypes.clear();
        if (i % 10 == 0) {
            for (auto &c : w.coins) {
                if (bi.GetMotionType(c.id) != EMotionType::Dynamic) continue;
                dyn++;
                if (c.inBoard) { inBoard++; continue; }
                if (bi.GetLinearVelocity(c.id).Length() > 0.5f) fast++;
                Vec3 pos(bi.GetPosition(c.id));
                for (auto &p : w.pushers) {
                    Vec3 d = pos - (p.base + p.offset);
                    if (std::fabs(d.GetX()) < p.half.GetX() && std::fabs(d.GetZ()) < p.half.GetZ() && d.GetY() > 0) {
                        onPusher++;
                        break;
                    }
                }
            }
            active += (long) w.system.GetNumActiveBodies(EBodyType::RigidBody);
        }
    }
    dump(w, cfg.name, 1);
    double sum = 0; for (double v : each) sum += v;
    std::vector<double> sorted = each; std::sort(sorted.begin(), sorted.end());
    double mean = sum / steps, p95 = sorted[(size_t) (steps * 0.95)], worst = sorted.back();
    long samples = (steps + 9) / 10;
    std::printf("   => %.1f ms de calcul par seconde de jeu (%g pas/s)\n", mean * cfg.hz, (double) cfg.hz);
    std::printf("%-20s pieces %4zu -> %4zu | %5.2f ms/pas (95%% %5.2f, pire %5.2f) | Jolt %5.2f, reste %4.2f | eveillees %6.1f, actives Jolt %6.1f | gagnees %3ld perdues %3ld | ejections %ld\n",
                cfg.name, n0, w.coins.size(), mean, p95, worst, w.updateMs / steps, w.otherMs / steps,
                (double) dyn / samples, (double) active / samples, won, lost, w.clamped);
    std::printf("   eveillees : sur un pousseur %.1f, dans la planche %.1f, plus vite que 0.5 u/s %.1f\n",
                (double) onPusher / samples, (double) inBoard / samples, (double) fast / samples);
    std::fflush(stdout);
}

/**
 * Tas de départ calculé sur le PC (même monde, même réglage que l'appli) : ce que fait CoinPusherSim.createWorld au premier
 * lancement, mais ici, une fois pour toutes. Écrit une ligne par pièce : x y z qx qy qz qw type.
 * ./coinpusher_bench level_game_<machine>.txt bake <fichier de sortie> [pas max]
 */
static int bake(const LevelData &L, const char *out, int maxSteps) {
    World w(L.boxes.data(), (int) L.boxes.size() / BOX_STRIDE, L.pushers.data(), (int) L.pushers.size() / 14, L.params.data(),
            withLevel(Tuning(), L), boardOf(L));
    for (size_t i = 0; i + 8 <= L.coins.size(); i += 8) addLevelCoin(w, &L.coins[i], !L.settle ? false : true);
    addLevelTowers(w, L);
    size_t n0 = w.coins.size();
    auto s0 = std::chrono::steady_clock::now();
    int n = L.settle ? w.settle(1.0f / 60, maxSteps) : 0;
    double ms = std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - s0).count();
    std::printf("tas calcule : %zu pieces au depart, tasse en %d pas (%.0f ms), %zu restent, %d figees, %d libres en mouvement\n",
                n0, n, ms, w.coins.size(), w.frozenCount(), w.freeActiveCount());
    FILE *f = std::fopen(out, "w");
    if (!f) { std::printf("ecriture impossible : %s\n", out); return 1; }
    const BodyInterface &bi = w.system.GetBodyInterfaceNoLock();
    for (auto &c : w.coins) {
        RVec3 p; Quat q; bi.GetPositionAndRotation(c.id, p, q);
        std::fprintf(f, "%.6f %.6f %.6f %.6f %.6f %.6f %.6f %d\n", (float) p.GetX(), (float) p.GetY(), (float) p.GetZ(),
                     q.GetX(), q.GetY(), q.GetZ(), q.GetW(), c.type);
    }
    std::fclose(f);
    return 0;
}

int main(int argc, char **argv) {
    const char *path = argc > 1 ? argv[1] : "level.txt";
    LevelData L;
    if (!loadLevel(path, L)) { std::printf("niveau introuvable : %s\n", path); return 1; }
    if (argc > 3 && std::strcmp(argv[2], "bake") == 0) return bake(L, argv[3], argc > 4 ? std::atoi(argv[4]) : 600);
    // Tas de départ de l'appli (assets/coinpusher/<machine>_pile.txt) en 4e argument, sauf pour fabriquer un tas.
    if (argc > 4 && !(argc > 2 && std::strcmp(argv[2], "pile") == 0)) {
        std::ifstream pf(argv[4]);
        if (pf) {
            std::vector<float> c; float v;
            while (pf >> v) c.push_back(v);
            if (c.size() >= 8) { L.coins = c; std::printf("tas de depart : %s (%zu pieces)\n", argv[4], c.size() / 8); }
        }
    }
    std::vector<Config> cfgs;
    Tuning cyl;                                   // réglage du pilote (cylindre)
    cyl.hullSides = 0; cyl.coinFriction = 0.32f; cyl.coinRestitution = 0.12f; cyl.staticRestitution = 0.05f;
    cyl.linearDamping = 0.05f; cyl.angularDamping = 0.15f; cyl.slop = 0.004f; cyl.sleepVelocity = 0.06f; cyl.sleepTime = 0.35f;
    cfgs.push_back({"a pilote cylindre", cyl, -1, -1});
    Tuning p;                                     // réglage installé (prisme « b »)
    cfgs.push_back({"b prisme (installe)", p, -1, -1});
    Tuning T0;                                    // réglage installé (G4)
    cfgs.push_back({"T0 installe", T0, -1, -1});
    Tuning R1 = T0; R1.hullSides = 0;
    cfgs.push_back({"R1 vrai cylindre", R1, -1, -1});
    Tuning R2 = T0; R2.hullSides = 48;
    cfgs.push_back({"R2 prisme 48", R2, -1, -1});
    Tuning R3 = T0; R3.hullSides = 64;
    cfgs.push_back({"R3 prisme 64", R3, -1, -1});

    if (argc > 2 && std::strcmp(argv[2], "load") == 0) {
        // ./coinpusher_bench level_game_<machine>.txt load <pieces> <allers-retours> [prefixe]
        size_t n = argc > 3 ? (size_t) std::atoi(argv[3]) : 1000;
        int cycles = argc > 4 ? std::atoi(argv[4]) : 3;
        fillTo(L, n);
        L.params[6] = 0;   // la forme vient du réglage
        std::vector<Config> lc;
        Tuning h64; h64.hullSides = 64; lc.push_back({"H64 installe", h64, -1, -1});
        // Contacts à l'échelle de notre monde, moins de sous-pas, sans secousse.
        Tuning c1 = h64; c1.pairCacheDist = 0.02f; c1.preserveDist = 0.05f; lc.push_back({"C1 contacts 0.02/0.05", c1, -1, -1});
        Tuning c2 = h64; c2.pairCacheDist = 0.05f; c2.preserveDist = 0.1f; lc.push_back({"C2 contacts 0.05/0.1", c2, -1, -1});
        Tuning c3 = h64; c3.preserveDist = 0.1f; lc.push_back({"C3 impulsions 0.1", c3, -1, -1});
        Tuning e8 = h64; e8.collisionSteps = 8; lc.push_back({"E8 sous-pas 8", e8, -1, -1});
        Tuning e8c = c2; e8c.collisionSteps = 8; lc.push_back({"E8C sous-pas 8 + C2", e8c, -1, -1});
        Tuning k0 = h64; k0.knockAmp = 0; lc.push_back({"K0 sans coup sec", k0, -1, -1});
        Tuning v1 = e8; v1.preserveDist = 0.1f; lc.push_back({"V1 s8 impulsions 0.1", v1, -1, -1});
        Tuning v2 = v1; v2.pairCacheDist = 0.02f; lc.push_back({"V2 s8 contacts 0.02/0.1", v2, -1, -1});
        Tuning v3 = e8c; v3.freezeVelocity = 0.25f; v3.freezeAngular = 1.2f; lc.push_back({"V3 E8C figer plus tot", v3, -1, -1});
        Tuning v4 = v2; v4.freezeVelocity = 0.25f; v4.freezeAngular = 1.2f; lc.push_back({"V4 V2 figer plus tot", v4, -1, -1});
        Tuning h16; h16.hullSides = 16; lc.push_back({"H16 prisme 16", h16, -1, -1});
        Tuning cy; cy.hullSides = 0; lc.push_back({"C cylindre", cy, -1, -1});
        auto S = [&](const char *name, int sub, int vel, int pos, int threads = 0) {
            Tuning y = h64; y.collisionSteps = sub; y.velocitySteps = vel; y.positionSteps = pos; y.jobThreads = threads;
            lc.push_back({name, y, -1, -1});
        };
        S("S6 v6 p2", 6, 6, 2);
        S("S3 v6 p2", 3, 6, 2);
        S("S12 v2 p1", 12, 2, 1);
        S("S12 v4 p1", 12, 4, 1);
        S("F1 un fil", 12, 6, 2, 1);
        S("F2 deux fils", 12, 6, 2, 2);
        // 04/12 : pas/s et sous-pas plus bas (objectif 1 000 pieces en mouvement). hz = pas par seconde.
        static char lnames[16][32]; static int lk = 0;
        for (int hz : {60, 45, 30}) for (int sub : {6, 4, 3, 2}) {
            Tuning y = h64; y.collisionSteps = sub;
            std::snprintf(lnames[lk], 32, "L%d x%d", hz, sub);
            lc.push_back({lnames[lk++], y, -1, -1, -1, (float) hz});
        }
        // 04/12 : passes du solveur a 60 pas/s x 4 sous-pas.
        static char vn[8][32]; static int vk = 0;
        for (int vel : {6, 4, 3, 2}) for (int pos : {2, 1}) {
            Tuning y = h64; y.collisionSteps = 4; y.velocitySteps = vel; y.positionSteps = pos;
            std::snprintf(vn[vk], 32, "V60 x4 v%d p%d", vel, pos);
            lc.push_back({vn[vk++], y, -1, -1, -1, 60.0f});
        }
        const char *only = argc > 5 ? argv[5] : nullptr;
        for (auto &c : lc) if (!only || std::strncmp(c.name, only, std::strlen(only)) == 0) load(L, c, cycles);
        return 0;
    }
    if (argc > 2 && std::strcmp(argv[2], "start") == 0) {
        startCheck(L, {"depart", Tuning(), -1, -1, -1, 60}, argc > 3 ? std::atoi(argv[3]) : 1);
        return 0;
    }
    if (argc > 2 && std::strcmp(argv[2], "idle") == 0) {
        int secs = argc > 3 ? std::atoi(argv[3]) : 40;
        Tuning base;
        Tuning hi = base; hi.carryMaxHeight = 6.0f;
        Config cs[] = {{"casino", base, 0.2f, 0.2f, 100, 60, 1}, {"avant", base, -1, -1, 390, 60, 0},
                         {"haut casino", hi, 0.2f, 0.2f, 100, 60, 1}};
        const char *only = argc > 4 ? argv[4] : nullptr;
        for (auto &c : cs) if (!only || std::strncmp(c.name, only, std::strlen(only)) == 0) idle(L, c, secs);
        return 0;
    }
    if (argc > 2 && std::strcmp(argv[2], "game") == 0) {
        int cycles = argc > 3 ? std::atoi(argv[3]) : 8;
        Tuning base;
        std::vector<Config> gc;
        gc.push_back({"G installe", base, -1, -1, -1, 60});   // 60 pas/s comme CoinPusherSim.STEP (03/12)
        // 04/12 : réglage Coin Pusher Casino (applyPreset 1) sur la table casino, contre le réglage d'avant (0).
        // Pesanteur : 25 chez eux pour des jetons 4 fois plus petits = 100 chez nous ; sol 0,2 et pousseur 0,2 comme eux.
        gc.push_back({"C avant", base, -1, -1, 390, 60, 0});
        gc.push_back({"C casino", base, 0.2f, 0.2f, 100, 60, 1});
        gc.push_back({"C casino g390", base, 0.2f, 0.2f, 390, 60, 1});
        gc.push_back({"C casino g200", base, 0.2f, 0.2f, 200, 60, 1});
        gc.push_back({"C avant g100", base, -1, -1, 100, 60, 0});
        // Variantes à la main (réglage 0 + champs du réglage casino) : ce qui coûte, ce qui fait sauter.
        Tuning cp = base; applyPreset(cp, 1);
        Tuning da = cp; da.linearDamping = 0.3f; da.angularDamping = 0.9f; da.inertiaMultiplier = 3;
        gc.push_back({"D casino amorti", da, 0.2f, 0.2f, 100, 60, 0});
        Tuning dr = cp; dr.coinRestitution = 0; dr.chipRestitution = 0;
        gc.push_back({"D casino sans rebond", dr, 0.2f, 0.2f, 100, 60, 0});
        Tuning dl = cp; dl.linearDamping = 0.1f; dl.angularDamping = 0.3f;
        gc.push_back({"D casino peu amorti", dl, 0.2f, 0.2f, 100, 60, 0});
        // Résultats (gagnées / éjections / sauts / ms par pas) dans le commentaire de applyPreset (coinpusher_core.h).
        Tuning dj = cp; dj.coinRestitution = 0; dj.minRestitutionSpeed = 8;
        gc.push_back({"F jetons seuls rebondissent", dj, 0.2f, 0.2f, 100, 60, 0});
        // 04/12, réveil des pièces figées : ancien (sous-pas de pesanteur compté, seuil 0,3), corrigé (0,08), corrigé à 0,3.
        Tuning q0 = base; q0.wakeGravityStep = false; q0.wakeApproach = 0.3f; gc.push_back({"Q ancien", q0, -1, -1, -1, 60});
        Tuning q1 = base; gc.push_back({"Q corrige", q1, -1, -1, -1, 60});
        Tuning q2 = base; q2.wakeApproach = 0.3f; gc.push_back({"Q corrige 0.3", q2, -1, -1, -1, 60});
        for (float v : {8.0f, 12.0f}) {
            static char dn[2][32]; static int dk = 0;
            Tuning ds = cp; ds.minRestitutionSpeed = v;
            std::snprintf(dn[dk], 32, "E rebond des %.0f u/s", v);
            gc.push_back({dn[dk++], ds, 0.2f, 0.2f, 100, 60, 0});
        }
        // Piles (03/12) : sans réveil de toute la pile, sans pièce du dessous plus lourde.
        Tuning gp0 = base; gp0.wakeAbove = false; gc.push_back({"G sans reveil des piles", gp0, -1, -1, -1, 60});
        Tuning gp1 = base; gp1.stackMassScale = 1; gc.push_back({"G sans piles rigides", gp1, -1, -1, -1, 60});
        Tuning gp2 = base; gp2.wakeAhead = false; gc.push_back({"G sans reveil avant le choc", gp2, -1, -1, -1, 60});
        Tuning gp3 = base; gp3.wakeAhead = false; gp3.wakeAbove = false; gp3.stackMassScale = 1;
        gc.push_back({"G aucun des trois", gp3, -1, -1, -1, 60});
        Tuning gp4 = base; gp4.stackMaxOffset = 10; gc.push_back({"G rigides partout", gp4, -1, -1, -1, 60});
        Tuning gp5 = base; gp5.stackMaxOffset = 0.25f; gc.push_back({"G rigides 0.25 r", gp5, -1, -1, -1, 60});
        Tuning p0 = base; p0.carry = false; gc.push_back({"P sans porter", p0, -1, -1});
        // Pièces portées (03/12) : aussi au recul (avant), sans libérer les pièces posées dessus.
        Tuning p1 = base; p1.carryRetreat = true; p1.carryReleaseAbove = false; gc.push_back({"P recul, sans contagion", p1, -1, -1});
        Tuning p2 = base; p2.carryRetreat = true; gc.push_back({"P recul, contagion", p2, -1, -1});
        Tuning p3 = base; p3.carryReleaseAbove = false; gc.push_back({"P avancee, sans contagion", p3, -1, -1});
        // Sous-pas (03/12, tas en vrac 1 étage) : 8 = −12 % de calcul, 6 = −24 %, mais deux fois plus de petits sauts.
        Tuning s1 = base; s1.collisionSteps = 8; gc.push_back({"S 8 sous-pas", s1, -1, -1});
        // Pièces lentes qui ne se figent jamais (tas en vrac) : gel plus tôt, tranche qui accroche au repos.
        Tuning f1 = base; f1.freezeVelocity = 0.25f; gc.push_back({"F gel 0.25", f1, -1, -1});
        Tuning f2 = base; f2.rimStaticSpeed = 0.3f; gc.push_back({"F tranche au repos 0.3", f2, -1, -1});
        Tuning f3 = base; f3.rimStaticSpeed = 0.6f; gc.push_back({"F tranche au repos 0.6", f3, -1, -1});
        Tuning f4 = base; f4.freezeVelocity = 0.25f; f4.rimStaticSpeed = 0.3f; gc.push_back({"F les deux", f4, -1, -1});
        Tuning s2 = base; s2.collisionSteps = 6; gc.push_back({"S 6 sous-pas", s2, -1, -1});
        // Tranche (03/12) : droite et accrocheuse (avant), biseau seul, glissante seule, plus ou moins glissante.
        Tuning b0 = base; b0.rimBevel = 0; b0.rimFriction = -1; gc.push_back({"B ancien bord", b0, -1, -1});
        Tuning b1 = base; b1.rimFriction = -1; gc.push_back({"B biseau seul", b1, -1, -1});
        Tuning b2 = base; b2.rimBevel = 0; gc.push_back({"B glissant seul", b2, -1, -1});
        Tuning b3 = base; b3.rimFriction = 0.05f; gc.push_back({"B tres glissant", b3, -1, -1});
        Tuning b4 = base; b4.rimBevel = 1.0f; gc.push_back({"B biseau fort", b4, -1, -1});
        Tuning b5 = base; b5.rimBevel = 0.5f; b5.rimFriction = 0.25f; gc.push_back({"B moyen", b5, -1, -1});
        Tuning l1 = base; l1.rimBevel = 0.25f; l1.rimFriction = 0.3f; gc.push_back({"L biseau 0.25 frott 0.3", l1, -1, -1});
        Tuning l2 = base; l2.rimBevel = 0.35f; l2.rimFriction = -1; gc.push_back({"L biseau 0.35 seul", l2, -1, -1});
        Tuning l3 = base; l3.rimBevel = 0.15f; l3.rimFriction = 0.2f; gc.push_back({"L biseau 0.15 frott 0.2", l3, -1, -1});
        Tuning g1 = base; g1.wakePenetration = 1.0f; gc.push_back({"G reveil tardif (ancien)", g1, -1, -1});
        Tuning g2 = base; g2.maxUpSpeed = 1000; g2.maxSideSpeed = 1000; gc.push_back({"G sans borne de vitesse", g2, -1, -1});
        Tuning g3 = base; g3.perCoinFreeze = false; gc.push_back({"G sans figer", g3, -1, -1});
        Tuning h1 = base; h1.knockAmp = 0; gc.push_back({"H sans secousse", h1, -1, -1});
        Tuning h2 = base; h2.knockAmp = 0; h2.pusherJerk = 0; gc.push_back({"H mouvement doux", h2, -1, -1});
        Tuning h3 = base; h3.lipLength = -1; gc.push_back({"H sans rebord", h3, -1, -1});
        Tuning h4 = base; h4.rescue = false; gc.push_back({"H sans filet", h4, -1, -1});
        Tuning h5 = base; h5.wakeApproach = 0.05f; h5.wakePenetration = 0.02f; gc.push_back({"H reveil tres tot", h5, -1, -1});
        Tuning h6 = base; h6.speculative = 0.0f; gc.push_back({"H sans contact anticipe", h6, -1, -1});
        // Forme des pièces (03/12, tas en vrac) : moins de faces (les X prennent la forme du réglage, pas du niveau).
        // Résultat : ~35 µs par pièce éveillée quelle que soit la forme (64, 48, 32, 24) ; écarts dans le bruit de la tablette.
        Tuning x48 = base; x48.hullSides = 48; gc.push_back({"X 48 faces", x48, -1, -1});
        Tuning x32 = base; x32.hullSides = 32; gc.push_back({"X 32 faces", x32, -1, -1});
        Tuning x24 = base; x24.hullSides = 24; gc.push_back({"X 24 faces", x24, -1, -1});
        // Pas de la physique (03/12, sa question) : 60 pas/s au lieu de 120, plus ou moins de sous-pas ;
        // « doux » = amortisseur : Jolt ne corrige que 10 % (ou 5 %) d'un enfoncement par passe au lieu de 20 %.
        Tuning r12 = base; r12.collisionSteps = 12; gc.push_back({"R120 12 (avant)", r12, -1, -1});
        gc.push_back({"R120 8", s1, -1, -1});
        for (int sub : {12, 8, 6}) {
            static char names[6][32];
            static int k = 0;
            Tuning r = base; r.collisionSteps = sub;
            std::snprintf(names[k], 32, "R60 %d", sub);
            gc.push_back({names[k++], r, -1, -1, -1, 60});
            r.baumgarte = 0.1f;
            std::snprintf(names[k], 32, "R60 %d doux", sub);
            gc.push_back({names[k++], r, -1, -1, -1, 60});
        }
        Tuning rt = base; rt.collisionSteps = 8; rt.baumgarte = 0.05f; gc.push_back({"R60 8 tres doux", rt, -1, -1, -1, 60});
        // 04/12 : 6 -> 4 -> 3 sous-pas a 60 pas/s (objectif 1 000 pieces).
        static char qn[8][32]; static int qk = 0;
        for (int sub : {6, 4, 3}) for (int hz : {60, 45}) {
            Tuning q = base; q.collisionSteps = sub;
            std::snprintf(qn[qk], 32, "Q%d x%d", hz, sub);
            gc.push_back({qn[qk++], q, -1, -1, -1, (float) hz});
        }
        for (int vel : {6, 4}) for (int pos : {2, 1}) {
            static char gv[4][32]; static int gj = 0;
            Tuning q = base; q.collisionSteps = 4; q.velocitySteps = vel; q.positionSteps = pos;
            std::snprintf(gv[gj], 32, "W60 x4 v%d p%d", vel, pos);
            gc.push_back({gv[gj++], q, -1, -1, -1, 60.0f});
        }
        const char *only = argc > 4 ? argv[4] : nullptr;
        for (auto &c : gc) {
            if (only && std::strncmp(c.name, only, std::strlen(only)) != 0) continue;
            if (c.name[0] == 'X') { LevelData L2 = L; L2.params[6] = 0; game(L2, c, cycles); }
            else game(L, c, cycles);
        }
        return 0;
    }
    if (argc > 2 && std::strcmp(argv[2], "towers") == 0) {
        // Réglages comparés pour les vraies piles : passes du solveur, frottement, sommeil pièce par pièce.
        std::vector<Config> tc;
        Tuning base;
        // Piles (03/12, table Tours) : réveil de toute la pile et pièce du dessous plus lourde, à 60 pas/s comme le jeu.
        tc.push_back({"P installe", base, -1, -1, -1, 60});
        Tuning pa = base; pa.wakeAbove = false; tc.push_back({"P sans reveil des piles", pa, -1, -1, -1, 60});
        Tuning pm = base; pm.stackMassScale = 1; tc.push_back({"P sans piles rigides", pm, -1, -1, -1, 60});
        Tuning pn = pa; pn.stackMassScale = 1; tc.push_back({"P ni l'un ni l'autre", pn, -1, -1, -1, 60});
        Tuning p5 = base; p5.stackMassScale = 0.5f; tc.push_back({"P rigides 0.5", p5, -1, -1, -1, 60});
        Tuning p1 = base; p1.stackMassScale = 0.1f; tc.push_back({"P rigides 0.1", p1, -1, -1, -1, 60});
        Tuning pw = base; pw.wakeAhead = false; tc.push_back({"P sans reveil avant le choc", pw, -1, -1, -1, 60});
        tc.push_back({"T0 installe", base, -1, -1});
        // Tours à 60 pas/s (03/12) : tiennent-elles avec 6 sous-pas (réglage du jeu), 8, 12 ? (W120 12 = ancien réglage)
        Tuning w12 = base; w12.collisionSteps = 12; tc.push_back({"W120 12 (avant)", w12, -1, -1});
        tc.push_back({"W60 6 (installe)", base, -1, -1, -1, 60});
        Tuning w8 = base; w8.collisionSteps = 8; tc.push_back({"W60 8", w8, -1, -1, -1, 60});
        tc.push_back({"W60 12", w12, -1, -1, -1, 60});
        Tuning v4 = base; v4.velocitySteps = 4; tc.push_back({"V4 passes 4", v4, -1, -1});
        Tuning v8 = base; v8.velocitySteps = 8; v8.positionSteps = 2; tc.push_back({"V8 passes 8", v8, -1, -1});
        Tuning v8n = v8; v8n.perCoinFreeze = false; tc.push_back({"V8 sans figer", v8n, -1, -1});
        Tuning f8 = v8; f8.coinFriction = 0.8f; tc.push_back({"V8 frottement 0.8", f8, -1, -1});
        Tuning s1 = v8; s1.collisionSteps = 1; tc.push_back({"V8 1 sous-pas", s1, -1, -1});
        // Mouvement du pousseur : doux (cosinus), demi-tour sec sans coup, coup réduit.
        Tuning m0 = base; m0.pusherJerk = 0; m0.knockAmp = 0; tc.push_back({"M T0 doux", m0, -1, -1});
        Tuning m1 = v8; m1.pusherJerk = 0; m1.knockAmp = 0; tc.push_back({"M V8 doux", m1, -1, -1});
        Tuning m2 = v8; m2.knockAmp = 0; tc.push_back({"M V8 sans coup", m2, -1, -1});
        Tuning m3 = v8; m3.pusherJerk = 0; m3.knockAmp = 0.05f; tc.push_back({"M V8 doux coup 0.05", m3, -1, -1});
        Tuning m4 = m1; m4.coinFriction = 0.8f; tc.push_back({"M V8 doux frott 0.8", m4, -1, -1});
        // Cause de l'effondrement d'une tour éveillée sans contact.
        tc.push_back({"S pesanteur 98", base, -1, -1, 98});
        tc.push_back({"S pesanteur 39", base, -1, -1, 39});
        Tuning sc = base; sc.hullSides = 0; tc.push_back({"S cylindre", sc, -1, -1});
        Tuning si = base; si.inertiaMultiplier = 1; tc.push_back({"S inertie 1", si, -1, -1});
        Tuning sv = base; sv.velocitySteps = 10; sv.positionSteps = 4; sv.collisionSteps = 1; tc.push_back({"S passes 10/4 1 sous-pas", sv, -1, -1});
        Tuning sr = base; sr.convexRadius = 0.0f; tc.push_back({"S rayon convexe 0", sr, -1, -1});
        Tuning sb = base; sb.baumgarte = 0.05f; sb.speculative = 0.05f; tc.push_back({"S baumgarte 0.05", sb, -1, -1});
        Tuning sd = base; sd.linearDamping = 2; sd.angularDamping = 4; tc.push_back({"S amorti fort", sd, -1, -1});
        // Plus de sous-pas à pesanteur réelle, ou pesanteur intermédiaire.
        Tuning x6 = base; x6.collisionSteps = 6; tc.push_back({"X sous-pas 6", x6, -1, -1});
        Tuning x10 = base; x10.collisionSteps = 10; tc.push_back({"X sous-pas 10", x10, -1, -1});
        Tuning x6v = x6; x6v.velocitySteps = 6; x6v.positionSteps = 2; tc.push_back({"X sous-pas 6 passes 6", x6v, -1, -1});
        tc.push_back({"X pesanteur 150", base, -1, -1, 150});
        tc.push_back({"X pesanteur 200 sous-pas 6", x6, -1, -1, 200});
        Tuning x6b = x6; x6b.baumgarte = 0.05f; tc.push_back({"X sous-pas 6 baumgarte 0.05", x6b, -1, -1});
        auto Y = [&](const char *name, int sub, int vel, int pos) {
            Tuning y = base; y.collisionSteps = sub; y.velocitySteps = vel; y.positionSteps = pos; tc.push_back({name, y, -1, -1});
        };
        Y("Y s8 v8 p2", 8, 8, 2);
        Y("Y s12 v6 p2", 12, 6, 2);
        Y("Y s8 v6 p4", 8, 6, 4);
        Y("Y s10 v10 p3", 10, 10, 3);
        Y("Y s16 v4 p1", 16, 4, 1);
        Y("Y s6 v12 p4", 6, 12, 4);
        // Pièces plus épaisses (demi-épaisseur en 5e argument) : combien de sous-pas faut-il encore ?
        Y("Z s12 v6 p2", 12, 6, 2);
        Y("Z s8 v6 p2", 8, 6, 2);
        Y("Z s6 v6 p2", 6, 6, 2);
        Y("Z s4 v6 p2", 4, 6, 2);
        Y("Z s3 v6 p2", 3, 6, 2);
        Y("Z s2 v8 p2", 2, 8, 2);
        for (int vel : {4, 3}) for (int pos : {2, 1}) {
            static char tv[4][32]; static int tj = 0;
            Tuning q = base; q.collisionSteps = 4; q.velocitySteps = vel; q.positionSteps = pos;
            std::snprintf(tv[tj], 32, "Q60 x4 v%d p%d", vel, pos);
            tc.push_back({tv[tj++], q, -1, -1, -1, 60});
        }
        for (int sub : {6, 4, 3}) {
            static char tn[4][32]; static int tk = 0;
            Tuning q = base; q.collisionSteps = sub;
            std::snprintf(tn[tk], 32, "Q60 x%d", sub);
            tc.push_back({tn[tk++], q, -1, -1, -1, 60});
        }
        if (argc > 4) L.params[2] = (float) std::atof(argv[4]);
        Tuning tc2 = base; tc2.pairCacheDist = 0.05f; tc2.preserveDist = 0.1f; tc.push_back({"C2 contacts 0.05/0.1", tc2, -1, -1});
        Tuning tc3 = base; tc3.preserveDist = 0.1f; tc.push_back({"C3 impulsions 0.1", tc3, -1, -1});
        Tuning te8 = tc2; te8.collisionSteps = 8; tc.push_back({"E8C sous-pas 8 + C2", te8, -1, -1});
        const char *only = argc > 3 && std::strcmp(argv[3], "all") != 0 ? argv[3] : nullptr;
        for (int n : {12, 20})
            for (auto &c : tc) if (!only || std::strncmp(c.name, only, std::strlen(only)) == 0) towers(L, c, n);
        return 0;
    }
    if (argc > 2 && std::strcmp(argv[2], "pile") == 0) {
        int cycles = argc > 3 ? std::atoi(argv[3]) : 20;
        int every = argc > 4 ? std::atoi(argv[4]) : 24;
        size_t maxCoins = argc > 5 ? (size_t) std::atoi(argv[5]) : 1000;   // plafond de pièces sur la machine
        Tuning t;   // sous-pas, passes de vitesse et de position en option (comparer les coûts)
        if (argc > 8) { t.collisionSteps = std::atoi(argv[6]); t.velocitySteps = std::atoi(argv[7]); t.positionSteps = std::atoi(argv[8]); }
        if (argc > 9) t.freezeVelocity = (float) std::atof(argv[9]);
        if (argc > 10) t.jobThreads = std::atoi(argv[10]);
        buildPile(L, t, cycles, every, maxCoins);
        return 0;
    }
    const char *only = argc > 2 && std::strcmp(argv[2], "all") != 0 ? argv[2] : nullptr;
    bool dumping = argc > 3 && std::strcmp(argv[3], "dump") == 0;
    for (auto &c : cfgs) if (!only || std::strncmp(c.name, only, std::strlen(only)) == 0) run(L, c, dumping);
    return 0;
}
