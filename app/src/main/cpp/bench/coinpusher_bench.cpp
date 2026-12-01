// Banc du coin pusher : exécutable lancé sur la tablette par adb (pas dans l'APK).
// Lit le vrai niveau (level.txt, écrit par CoinPusherLevelDumpTest) et compare des réglages.
//
// Construction (PowerShell, depuis la racine du projet) :
//   cmake -S app/src/main/cpp/bench -B <dossier> -G Ninja -DCMAKE_TOOLCHAIN_FILE=<ndk>/build/cmake/android.toolchain.cmake
//         -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release
//   adb push <dossier>/coinpusher_bench level.txt /data/local/tmp/cpbench/
//   adb shell "cd /data/local/tmp/cpbench && ./coinpusher_bench level.txt [prefixe_reglage] [dump]"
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

using namespace cp;

struct LevelData { std::vector<float> params, boxes, pushers, coins, drop; };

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
        if (tag == "params") { L.params = v; L.params.resize(7, 0.0f); }
        else if (tag == "boxes") L.boxes = v;
        else if (tag == "pushers") L.pushers = v;
        else if (tag == "coins") L.coins = v;
        else if (tag == "drop") L.drop = v;
    }
    return !L.params.empty();
}

struct Config { const char *name; Tuning t; float floorFriction; float pusherFriction; float gravity = -1; };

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
    if (cfg.floorFriction >= 0) for (size_t i = 0; i + 6 < boxes.size(); i += 7) boxes[i + 6] = cfg.floorFriction;
    std::vector<float> pushers = L.pushers;
    if (cfg.pusherFriction >= 0) for (size_t i = 0; i + 13 < pushers.size(); i += 14) pushers[i + 13] = cfg.pusherFriction;
    std::vector<float> params = L.params;
    if (cfg.gravity > 0) params[0] = cfg.gravity;
    World w(boxes.data(), (int) boxes.size() / 7, pushers.data(), (int) pushers.size() / 14, params.data(), cfg.t);
    for (size_t i = 0; i + 8 <= L.coins.size(); i += 8) {
        const float *c = &L.coins[i];
        w.addCoin(c[0], c[1], c[2], c[3], c[4], c[5], c[6], 0, 0, 0, (int) c[7], true);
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
static void buildPile(const LevelData &L, const Tuning &t, int cycles, int every) {
    World w(L.boxes.data(), (int) L.boxes.size() / 7, L.pushers.data(), (int) L.pushers.size() / 14, L.params.data(), t);
    for (size_t i = 0; i + 8 <= L.coins.size(); i += 8) {
        const float *c = &L.coins[i];
        w.addCoin(c[0], c[1], c[2], c[3], c[4], c[5], c[6], 0, 0, 0, (int) c[7], true);
    }
    const float dt = 1.0f / 120.0f, period = L.pushers[10];
    uint32 rng = 777;
    auto rnd = [&]() { rng = rng * 1664525u + 1013904223u; return (rng >> 8) / 16777216.0f; };
    const float dropY = L.drop[0], dropZ = L.drop[1], hw = L.drop[2];
    int n = (int) (cycles * period / dt);
    for (int i = 0; i < n; ++i) {
        if (i % every == 0) {
            float x = (rnd() * 2 - 1) * (hw - 0.6f);
            float a = rnd() * 6.2832f, tilt = (rnd() - 0.5f) * 0.5f, s = std::sin(tilt / 2);
            float r = rnd();
            w.addCoin(x, dropY, dropZ, std::cos(a) * s, 0, std::sin(a) * s, std::cos(tilt / 2), 0, -3, 0.4f,
                      r < 0.5f ? 0 : r < 0.8f ? 1 : 2, true);
        }
        w.step(dt);
    }
    // Encore deux allers-retours sans lâcher, puis arrêt pile au moment où le pousseur est reculé.
    int rest = (int) std::lround((2 * period + (period - std::fmod(w.time, period))) / dt);
    for (int i = 0; i < rest; ++i) w.step(dt);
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

int main(int argc, char **argv) {
    const char *path = argc > 1 ? argv[1] : "level.txt";
    LevelData L;
    if (!loadLevel(path, L)) { std::printf("niveau introuvable : %s\n", path); return 1; }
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

    if (argc > 2 && std::strcmp(argv[2], "pile") == 0) {
        int cycles = argc > 3 ? std::atoi(argv[3]) : 20;
        int every = argc > 4 ? std::atoi(argv[4]) : 24;
        buildPile(L, Tuning(), cycles, every);
        return 0;
    }
    const char *only = argc > 2 && std::strcmp(argv[2], "all") != 0 ? argv[2] : nullptr;
    bool dumping = argc > 3 && std::strcmp(argv[3], "dump") == 0;
    for (auto &c : cfgs) if (!only || std::strncmp(c.name, only, std::strlen(only)) == 0) run(L, c, dumping);
    return 0;
}
