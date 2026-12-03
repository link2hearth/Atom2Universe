package com.Atom2Universe.app.games.coinpusher

/**
 * Shaders GLSL ES 3.0 du coin pusher. Les pièces sont dessinées toutes ensemble (instancing).
 * Éclairage commun ([LIGHT]) : lumière principale avec ombre (limitée à la machine), lumière d'ambiance,
 * quatre projecteurs (flaques de lumière), reflets ; vignette sur les bords de l'écran.
 */
object CoinPusherShaders {

    private const val QROT = """
vec3 qrot(vec4 q, vec3 v) { return v + 2.0 * cross(q.xyz, cross(q.xyz, v) + q.w * v); }
"""

    /** Jetons (types 3 à 7) : pièce agrandie de uChip = (rayon, épaisseur), propre à chaque machine (CpLevel.chipRadiusScale). */
    private const val CHIP_SCALE = """
uniform vec2 uChip;
vec3 chipScale(float t) { return t > 2.5 ? vec3(uChip.x, uChip.y, uChip.x) : vec3(1.0); }
"""

    private const val LIGHT = """
uniform vec3 uEye;
uniform vec3 uLightDir;
uniform vec3 uKeyCol;
uniform vec3 uAmbTop;
uniform vec3 uAmbBottom;
uniform vec3 uAccent;
uniform vec4 uPool;
uniform vec2 uView;
uniform sampler2DShadow uShadowMap;
uniform float uShadowTexel;

float shadowAt(vec4 s) {
    vec3 p = s.xyz / s.w * 0.5 + 0.5;
    if (p.x < 0.0 || p.x > 1.0 || p.y < 0.0 || p.y > 1.0 || p.z > 1.0) return 1.0;
    p.z -= 0.0018;
    return texture(uShadowMap, p);
}
// 1 dans la machine, 0 dans la salle : la lumière principale n'éclaire que la machine.
float keyMask(vec3 p) {
    float d = max(max(abs(p.x) - uPool.x, p.z - uPool.y), uPool.z - p.z);
    return 1.0 - smoothstep(0.0, uPool.w, d);
}
vec3 ambientAt(vec3 p, vec3 n) {
    return mix(uAmbBottom, uAmbTop, n.y * 0.5 + 0.5) * (1.0 + 1.5 * keyMask(p));
}
vec3 env(vec3 r) {
    vec3 c = mix(uAmbBottom * 2.0, uKeyCol * 0.95, smoothstep(-0.25, 0.85, r.y));
    c += uKeyCol * 1.2 * pow(max(dot(r, normalize(vec3(0.5, 0.75, -0.45))), 0.0), 30.0);
    c += uAccent * 0.55 * pow(max(dot(r, normalize(vec3(-0.9, 0.25, 0.1))), 0.0), 12.0);
    return c;
}
// Lumière principale (ombrée, réservée à la machine). Les projecteurs de la salle sont calculés aux sommets.
void lighting(vec3 p, vec3 n, vec3 v, float shin, float sh, out vec3 dif, out vec3 spc) {
    float km = keyMask(p) * sh;
    float nl = max(dot(n, uLightDir), 0.0);
    dif = uKeyCol * nl * km;
    spc = uKeyCol * pow(max(dot(n, normalize(uLightDir + v)), 0.0), shin) * km * step(0.001, nl);
}
vec3 finish(vec3 c) {
    c = c / (1.0 + c * 0.22);
    vec2 q = gl_FragCoord.xy / uView;
    float vg = sqrt(sqrt(max(16.0 * q.x * q.y * (1.0 - q.x) * (1.0 - q.y), 0.0)));
    return c * mix(0.5, 1.0, vg);
}
"""

    private const val NOISE = """
// Hasard lu dans une image 256 x 256 préparée une fois (filtrage linéaire = bruit de valeurs).
uniform sampler2D uNoise;
float hash12(vec2 p) { return texelFetch(uNoise, ivec2(mod(floor(p), 256.0)), 0).r; }
float vnoise(vec2 p) { return texture(uNoise, (p + 0.5) / 256.0).r; }
float fbm(vec2 p) {
    return (vnoise(p) * 0.5 + vnoise(p * 2.03 + 7.1) * 0.25 + vnoise(p * 4.01 + 3.3) * 0.125) / 0.875;
}
"""

    // ---------- Pièces ----------
    const val COIN_VS = """#version 300 es
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
layout(location=3) in vec3 iPos;
layout(location=4) in vec4 iRot;
layout(location=5) in float iType;
uniform mat4 uViewProj;
uniform mat4 uLightViewProj;
out vec3 vLocal;
out vec3 vLocalN;
out vec3 vWorld;
out vec4 vShadow;
flat out vec4 vRot;
flat out float vType;
$QROT
$CHIP_SCALE
void main() {
    vec3 w = qrot(iRot, aPos * chipScale(iType)) + iPos;
    vLocal = aPos; vLocalN = aNormal; vWorld = w; vRot = iRot; vType = iType;
    vShadow = uLightViewProj * vec4(w, 1.0);
    gl_Position = uViewProj * vec4(w, 1.0);
}
"""

    const val COIN_FS = """#version 300 es
precision highp float;
precision highp sampler2DShadow;
in vec3 vLocal;
in vec3 vLocalN;
in vec3 vWorld;
in vec4 vShadow;
flat in vec4 vRot;
flat in float vType;
uniform float uRadius;
out vec4 frag;
$QROT
$LIGHT

float sdStar(vec2 p, float r, float rf) {
    const vec2 k1 = vec2(0.809016994375, -0.587785252292);
    const vec2 k2 = vec2(-k1.x, k1.y);
    p.x = abs(p.x);
    p -= 2.0 * max(dot(k1, p), 0.0) * k1;
    p -= 2.0 * max(dot(k2, p), 0.0) * k2;
    p.x = abs(p.x);
    p.y -= r;
    vec2 ba = rf * vec2(-k1.y, k1.x) - vec2(0.0, 1.0);
    float h = clamp(dot(p, ba) / dot(ba, ba), 0.0, r);
    return length(p - ba * h) * sign(p.y * ba.x - p.x * ba.y);
}
float sdHex(vec2 p, float r) {
    const vec3 k = vec3(-0.866025404, 0.5, 0.577350269);
    p = abs(p);
    p -= 2.0 * min(dot(k.xy, p), 0.0) * k.xy;
    p -= vec2(clamp(p.x, -k.z * r, k.z * r), r);
    return length(p) * sign(p.y);
}
// Relief d'une face (0 = fond, 1 = rebord) ; u en unités de rayon.
float relief(vec2 u) {
    float r = length(u);
    float h = smoothstep(0.80, 0.86, r);
    h += 0.55 * (smoothstep(0.60, 0.62, r) - smoothstep(0.65, 0.67, r));
    float d;
    if (vType < 0.5) d = sdStar(vec2(u.x, -u.y), 0.46, 0.45);
    else if (vType < 1.5) d = min(abs(length(u) - 0.36) - 0.04, length(u) - 0.11);
    else d = abs(sdHex(u, 0.34)) - 0.05;
    h += 0.6 * (1.0 - smoothstep(-0.015, 0.015, d));
    return h;
}

void main() {
    vec3 v = normalize(uEye - vWorld);
    float sh = shadowAt(vShadow);
    if (vType > 2.5) {
        // Jeton de casino : plastique de couleur, créneaux blancs sur le bord du dessus et sur la tranche.
        vec3 cn = normalize(vLocalN);
        float a = atan(vLocal.z, vLocal.x);
        bool block = fract(a * 4.0 / 3.14159265) < 0.5;
        vec3 topCol = vec3(0.46, 0.13, 0.66);        // 3 : violet
        vec3 sideCol = topCol;
        if (vType > 6.5) { topCol = vec3(0.10, 0.78, 0.20); sideCol = topCol; }              // 7 : vert
        else if (vType > 5.5) { topCol = vec3(0.06, 0.66, 0.60); sideCol = topCol; }         // 6 : turquoise
        else if (vType > 4.5) { topCol = vec3(0.86, 0.14, 0.78); sideCol = vec3(0.10, 0.70, 0.18); }   // 5 : rose, tranche verte
        else if (vType > 3.5) { topCol = vec3(0.95, 0.84, 0.10); sideCol = topCol; }         // 4 : jaune
        vec3 white = vec3(0.95, 0.94, 0.97);
        vec3 cb = topCol;
        if (abs(cn.y) > 0.5) {
            float rr = length(vLocal.xz) / uRadius;
            if (rr > 0.68 && rr < 0.92 && block) cb = white;
            if (rr > 0.45 && rr < 0.51) cb = white;
        } else cb = block ? white : sideCol;
        vec3 wn = normalize(qrot(vRot, cn));
        vec3 dif, spc;
        lighting(vWorld, wn, v, 50.0, sh, dif, spc);
        vec3 col = cb * (ambientAt(vWorld, wn) + dif * 0.9) + spc * 0.6;
        frag = vec4(finish(col), 1.0);
        return;
    }
    vec3 base;
    if (vType < 0.5) base = vec3(1.0, 0.76, 0.33);
    else if (vType < 1.5) base = vec3(0.86, 0.88, 0.92);
    else base = vec3(0.92, 0.52, 0.32);

    vec3 n = normalize(vLocalN);
    float ao = 1.0;
    if (abs(n.y) > 0.5) {
        vec2 u = vLocal.xz / uRadius;
        float e = 0.012;
        float h = relief(u);
        float hx = relief(u + vec2(e, 0.0)) - h;
        float hz = relief(u + vec2(0.0, e)) - h;
        n = normalize(n - vec3(hx / e, 0.0, hz / e) * 0.03);
        ao = mix(0.72, 1.0, clamp(h, 0.0, 1.0));
    } else {
        // Tranche crantée.
        float a = atan(vLocal.z, vLocal.x);
        vec3 t = vec3(-sin(a), 0.0, cos(a));
        n = normalize(n + t * 0.22 * sin(a * 70.0));
        ao = 0.85;
    }
    vec3 wn = normalize(qrot(vRot, n));
    vec3 dif, spc;
    lighting(vWorld, wn, v, 90.0, sh, dif, spc);
    vec3 r = reflect(-v, wn);
    float fres = 0.15 + 0.85 * pow(1.0 - max(dot(wn, v), 0.0), 5.0);
    vec3 col = base * env(r) * mix(0.55, 1.0, sh) * 0.85;
    col += base * dif * 0.35;
    col += mix(base, vec3(1.0), fres) * spc * 2.2;
    col *= ao;
    frag = vec4(finish(col), 1.0);
}
"""

    const val COIN_DEPTH_VS = """#version 300 es
layout(location=0) in vec3 aPos;
layout(location=3) in vec3 iPos;
layout(location=4) in vec4 iRot;
layout(location=5) in float iType;
uniform mat4 uLightViewProj;
$QROT
$CHIP_SCALE
void main() { gl_Position = uLightViewProj * vec4(qrot(iRot, aPos * chipScale(iType)) + iPos, 1.0); }
"""

    // ---------- Écran des rouleaux (machine à sous) : image dessinée par CoinPusherReels, sans éclairage ----------
    const val PANEL_VS = """#version 300 es
layout(location=0) in vec3 aPos;
layout(location=1) in vec2 aUv;
uniform mat4 uViewProj;
out vec2 vUv;
void main() { vUv = aUv; gl_Position = uViewProj * vec4(aPos, 1.0); }
"""

    const val PANEL_FS = """#version 300 es
precision mediump float;
in vec2 vUv;
uniform sampler2D uTex;
out vec4 frag;
void main() { frag = vec4(texture(uTex, vUv).rgb, 1.0); }
"""

    // ---------- Décor (caisson, salle, pousseurs) : sommets x y z, normale, couleur + lueur, matière ----------
    const val SCENE_VS = """#version 300 es
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
layout(location=2) in vec4 aColor;
layout(location=3) in float aMat;
uniform mat4 uViewProj;
uniform mat4 uLightViewProj;
uniform mat4 uModel;
uniform vec3 uSpotPos[4];
uniform vec4 uSpotDir[4];
uniform vec3 uSpotCol[4];
uniform float uSpotOn;
out vec3 vWorld;
out vec3 vNormal;
out vec3 vObj;
out vec3 vObjN;
out vec4 vColor;
out vec4 vShadow;
out vec3 vSpot;
flat out float vMat;
// Flaques des projecteurs, aux sommets (sol et murs de la salle sont découpés en grille).
vec3 spotsAt(vec3 p, vec3 n) {
    vec3 s = vec3(0.0);
    if (uSpotOn < 0.5) return s;
    for (int i = 0; i < 4; i++) {
        vec3 L = uSpotPos[i] - p;
        float d2 = dot(L, L);
        L *= inversesqrt(d2);
        float c0 = uSpotDir[i].w;
        float cone = smoothstep(c0, mix(c0, 1.0, 0.45), dot(-L, uSpotDir[i].xyz));
        s += uSpotCol[i] * max(dot(n, L), 0.0) * cone / (1.0 + d2 * 0.0012);
    }
    return s;
}
void main() {
    vec4 w = uModel * vec4(aPos, 1.0);
    vWorld = w.xyz; vNormal = mat3(uModel) * aNormal; vColor = aColor; vMat = aMat;
    vObj = aPos; vObjN = aNormal;
    vSpot = spotsAt(w.xyz, normalize(vNormal));
    vShadow = uLightViewProj * w;
    gl_Position = uViewProj * w;
}
"""

    const val SCENE_FS = """#version 300 es
precision highp float;
precision highp sampler2DShadow;
in vec3 vWorld;
in vec3 vNormal;
in vec3 vObj;
in vec3 vObjN;
in vec4 vColor;
in vec4 vShadow;
in vec3 vSpot;
flat in float vMat;
uniform float uTime;
uniform float uAlpha;
uniform vec3 uArtCenter;
uniform float uArtRadius;
uniform vec2 uHands;
out vec4 frag;
$LIGHT
$NOISE

float sdSeg(vec2 p, vec2 b) { float h = clamp(dot(p, b) / dot(b, b), 0.0, 1.0); return length(p - b * h); }

// Planches le long de u, larges de 1,1, joints sombres, veines.
vec3 matWood(vec2 uv, vec3 tint) {
    float row = floor(uv.y / 1.1);
    float rh = hash12(vec2(row, 3.7));
    float u = uv.x + rh * 17.0;
    float seg = floor(u / 7.0);
    float sh = hash12(vec2(row * 1.7, seg));
    float g = fbm(vec2(u * 0.22, uv.y * 4.5 + rh * 31.0));
    float grain = 0.5 + 0.5 * sin(uv.y * 26.0 + g * 10.0 + sh * 6.0);
    vec3 c = tint * (0.72 + 0.45 * sh) * (0.84 + 0.16 * grain) * (0.8 + 0.35 * g);
    float fy = fract(uv.y / 1.1); float fx = fract(u / 7.0);
    float gap = smoothstep(0.0, 0.03, fy) * smoothstep(1.0, 0.97, fy) * smoothstep(0.0, 0.006, fx) * smoothstep(1.0, 0.994, fx);
    return c * mix(0.3, 1.0, gap);
}

void main() {
    vec3 base = vColor.rgb;
    float glow = vColor.a;
    vec3 p = vWorld;
    vec3 n = normalize(vNormal);
    vec3 v = normalize(uEye - p);
    if (glow > 0.01) {
        float pulse = 0.85 + 0.15 * sin(uTime * 3.0 + p.z * 0.9 + p.x * 0.4);
        frag = vec4(finish(base * (1.0 + glow * 0.9) * pulse), 1.0);
        return;
    }
    if (uAlpha < 0.99) {
        // Vitre : reflets en biais et brillance, le reste laisse voir à travers.
        if (dot(n, v) < 0.0) n = -n;
        float streak = smoothstep(0.42, 0.5, abs(fract((p.x + p.z * 0.6 + p.y * 0.8) * 0.09) - 0.5));
        float fr = pow(1.0 - abs(dot(n, v)), 3.0);
        float sg = pow(max(dot(n, normalize(uLightDir + v)), 0.0), 60.0);
        vec3 gc = vec3(0.8, 0.9, 1.0) * (0.25 + streak * 0.35) + uKeyCol * sg * 1.5 + env(reflect(-v, n)) * fr * 0.4;
        frag = vec4(finish(gc), clamp(uAlpha + streak * 0.14 + fr * 0.3 + sg * 0.5, 0.0, 0.8));
        return;
    }
    int m = int(vMat + 0.5);
    // Motifs dans le repère de l'objet : ils suivent ce qui bouge (pousseurs, porte, engrenages).
    vec3 q = vObj;
    vec3 on = normalize(vObjN);
    bool top = abs(on.y) > 0.6;
    bool sideX = abs(on.x) > abs(on.z);
    vec2 uv = top ? q.xz : (sideX ? vec2(q.z, q.y) : q.xy);
    float shin = 40.0, specK = 0.3, metal = 0.0, coat = 0.0, sheen = 0.0;
    vec3 emis = vec3(0.0);
    if (m == 0) { shin = 70.0; specK = 0.55; coat = 0.35; }
    else if (m == 1 || m == 2) { metal = 1.0; }
    else if (m == 3) { base = matWood(top ? vec2(q.z, q.x) : uv, base); shin = 24.0; specK = 0.18; coat = 0.1; }
    else if (m == 4) {
        base *= 0.88 + 0.12 * vnoise(uv * 32.0);
        shin = 6.0; specK = 0.03; sheen = 0.35;
    } else if (m == 5) {
        float mm = fbm(uv * 0.5 + 3.0);
        float w1 = 1.0 - abs(sin(uv.x * 0.55 + uv.y * 0.35 + mm * 6.5));
        float w2 = 1.0 - abs(sin(uv.x * 1.6 - uv.y * 1.2 + mm * 9.0));
        float vein = pow(w1, 24.0) + 0.35 * pow(w2, 40.0);
        base *= (0.95 + 0.05 * mm) * (1.0 - 0.22 * clamp(vein, 0.0, 1.0));
        shin = 90.0; specK = 0.6; coat = 0.25;
    } else if (m == 6) {
        // Pierres maçonnées (cellules), joints sombres.
        vec2 g = uv * 0.55; vec2 gi = floor(g); vec2 gf = fract(g);
        float d1 = 8.0, d2 = 8.0, id = 0.0;
        for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
            vec2 o = vec2(float(x), float(y));
            vec2 r = o + vec2(hash12(gi + o), hash12(gi + o + 17.0)) * 0.8 + 0.1 - gf;
            float d = dot(r, r);
            if (d < d1) { d2 = d1; d1 = d; id = hash12(gi + o + 3.0); } else if (d < d2) d2 = d;
        }
        float edge = sqrt(d2) - sqrt(d1);
        base *= (0.62 + 0.5 * id) * (0.78 + 0.32 * vnoise(uv * 2.7)) * mix(0.28, 1.0, smoothstep(0.04, 0.16, edge));
        shin = 10.0; specK = 0.04;
    } else if (m == 7) {
        // Rideau de velours : plis verticaux.
        float u = sideX ? q.z : q.x;
        float ph = u * 1.7 + sin(u * 0.45) * 2.2;
        vec3 t = sideX ? vec3(0.0, 0.0, 1.0) : vec3(1.0, 0.0, 0.0);
        n = normalize(n + t * cos(ph) * 0.9);
        base *= (0.55 + 0.45 * (0.5 + 0.5 * sin(ph))) * (0.9 + 0.1 * vnoise(vec2(u * 3.0, q.y * 0.4)));
        shin = 8.0; specK = 0.05; sheen = 0.7;
    } else if (m == 8) {
        // Moquette : losanges, points et étoiles dorés.
        vec2 qm = uv * 0.42; vec2 c = fract(qm) - 0.5;
        float d = abs(c.x) + abs(c.y);
        float ring = smoothstep(0.37, 0.34, d) - smoothstep(0.31, 0.28, d);
        float dt = smoothstep(0.1, 0.07, length(c));
        float st = smoothstep(0.06, 0.035, length(fract(qm + 0.5) - 0.5));
        base *= 0.82 + 0.18 * vnoise(uv * 28.0);
        base = mix(base, vec3(0.78, 0.56, 0.22) * 0.65, clamp(ring + dt + st * 0.8, 0.0, 1.0) * 0.85);
        shin = 6.0; specK = 0.02; sheen = 0.2;
    } else if (m == 9) {
        base *= 0.84 + 0.16 * vnoise(vec2(uv.x * 0.5, uv.y * 70.0));
        metal = 0.55; shin = 45.0;
    } else if (m == 10) {
        // Soleil : rayons qui tournent lentement depuis le bas du fronton, cœur doré.
        vec2 d = q.xy - uArtCenter.xy;
        float a = atan(d.x, d.y) + uTime * 0.12;
        float r = length(d);
        float rays = smoothstep(0.42, 0.58, abs(fract(a * 18.0 / 6.2831853) - 0.5) * 2.0);
        base = mix(base, base * 2.2 + vec3(0.14, 0.09, 0.0), rays) * max(0.45, 1.25 - 0.08 * r);
        base = mix(base, vec3(1.0, 0.8, 0.35), smoothstep(1.3, 1.1, r));
        emis = base * 0.35;
        shin = 40.0; specK = 0.35; coat = 0.2;
    } else if (m == 11) { shin = 8.0; specK = 0.04; }
    else if (m == 12) {
        // Horloge : cadran crème, graduations, aiguilles à l'heure du téléphone, anneau de laiton.
        vec2 d = q.xy - uArtCenter.xy;
        float R = uArtRadius;
        float r = length(d) / R;
        shin = 70.0; specK = 0.55; coat = 0.3;
        if (r < 1.0) {
            vec3 face = vec3(0.95, 0.9, 0.78) * (1.0 - 0.18 * r * r);
            float ang = atan(d.x, d.y);
            float hk = abs(fract(ang / 6.2831853 * 12.0 + 0.5) - 0.5) * 0.5236 * r * R;
            float mk = abs(fract(ang / 6.2831853 * 60.0 + 0.5) - 0.5) * 0.10472 * r * R;
            float tick = (1.0 - smoothstep(0.05, 0.07, hk)) * step(0.72, r) * step(r, 0.9);
            tick = max(tick, (1.0 - smoothstep(0.012, 0.025, mk)) * step(0.84, r) * step(r, 0.9));
            vec2 hd = vec2(sin(uHands.x), cos(uHands.x)); vec2 md = vec2(sin(uHands.y), cos(uHands.y));
            float hand = min(sdSeg(d, hd * R * 0.5) - R * 0.045, sdSeg(d, md * R * 0.78) - R * 0.028);
            hand = min(hand, length(d) - R * 0.07);
            float ink = max(tick, 1.0 - smoothstep(0.0, 0.02, hand));
            base = mix(face, vec3(0.08, 0.07, 0.06), ink);
            emis = face * 0.15 * (1.0 - ink);
        } else if (r < 1.12) { base = vec3(0.95, 0.72, 0.32); metal = 1.0; }
    } else if (m == 13) {
        // Panneau de petites lampes qui ondulent.
        vec2 g = uv * 2.6; vec2 c = fract(g) - 0.5;
        float led = smoothstep(0.26, 0.16, length(c));
        float on = 0.5 + 0.5 * sin(uTime * 2.4 - uv.x * 0.55 + uv.y * 0.9 + hash12(floor(g)) * 0.8);
        base *= 1.0 - 0.3 * led;
        emis = uAccent * led * (0.1 + 0.9 * on * on) * 0.9;
        shin = 50.0; specK = 0.3; coat = 0.15;
    } else if (m == 14) {
        // Papier peint : filets dorés et losanges.
        float u = sideX ? q.z : q.x;
        float cu = fract(u * 0.3);
        float line = min(cu, 1.0 - cu) * 3.333;
        float stripe = 1.0 - smoothstep(0.04, 0.08, line);
        vec2 qd = vec2(cu - 0.5, fract(q.y * 0.3) - 0.5);
        float dia = 1.0 - smoothstep(0.1, 0.13, abs(qd.x) + abs(qd.y) * 0.7);
        base *= 0.9 + 0.1 * vnoise(uv * 5.0);
        base = mix(base, vec3(0.8, 0.6, 0.25) * 0.7, max(stripe, dia * 0.8));
        shin = 20.0; specK = 0.1;
    } else if (m == 15) {
        // Plaques hexagonales bombées : joint sombre, bord clair, nervures en biais.
        vec2 g = uv * 0.38;
        vec2 hs = vec2(1.0, 1.7320508);
        vec2 ha = mod(g, hs) - hs * 0.5;
        vec2 hb = mod(g - hs * 0.5, hs) - hs * 0.5;
        vec2 gv = dot(ha, ha) < dot(hb, hb) ? ha : hb;
        vec2 pa = abs(gv);
        float hd = max(dot(pa, vec2(0.5, 0.8660254)), pa.x);
        float joint = smoothstep(0.40, 0.47, hd);
        float rim = smoothstep(0.30, 0.40, hd) * (1.0 - joint);
        float rib = 0.5 + 0.5 * sin((gv.x + gv.y) * 40.0);
        base *= mix(1.0, 0.18, joint) * (0.86 + 0.14 * rib) * (1.0 + 0.5 * rim);
        shin = 55.0; specK = 0.5; coat = 0.3;
    }
    float sh = shadowAt(vShadow);
    vec3 dif, spc;
    lighting(p, n, v, shin, sh, dif, spc);
    dif += vSpot;
    float ndv = max(dot(n, v), 0.0);
    float fres = 0.04 + 0.96 * pow(1.0 - ndv, 5.0);
    float km = keyMask(p);
    vec3 amb = ambientAt(p, n);
    vec3 col;
    if (metal > 0.0) {
        vec3 r = reflect(-v, n);
        vec3 mc = base * env(r) * mix(0.6, 1.0, sh) * 0.9 * mix(0.3, 1.0, km) + base * dif * 0.3
                + mix(base, vec3(1.0), fres) * spc * 2.0;
        vec3 dc = base * (amb + dif) + spc * 0.5;
        col = mix(dc, mc, metal);
    } else {
        col = base * (amb + dif) + spc * specK;
        col += env(reflect(-v, n)) * fres * coat * mix(0.3, 1.0, km);
        col += base * sheen * pow(1.0 - ndv, 2.5) * (amb * 2.0 + dif);
    }
    col += emis;
    frag = vec4(finish(col), 1.0);
}
"""

    const val SCENE_DEPTH_VS = """#version 300 es
layout(location=0) in vec3 aPos;
uniform mat4 uLightViewProj;
uniform mat4 uModel;
void main() { gl_Position = uLightViewProj * uModel * vec4(aPos, 1.0); }
"""

    /** Faisceaux des projecteurs : ajoutés à l'image, plus forts au centre du cône et près du projecteur. */
    const val BEAM_FS = """#version 300 es
precision mediump float;
in vec3 vWorld;
in vec3 vNormal;
in vec4 vColor;
uniform vec3 uEye;
uniform float uBeam;
out vec4 frag;
void main() {
    vec3 v = normalize(uEye - vWorld);
    float e = abs(dot(normalize(vNormal), v));
    float t = vColor.a;
    float a = e * e * (1.0 - t) * (0.4 + 0.6 * smoothstep(0.0, 0.15, t));
    frag = vec4(vColor.rgb * a * uBeam, 1.0);
}
"""

    // ---------- Petites lampes : halos face à la caméra, ajoutés à l'image ----------
    const val LAMP_VS = """#version 300 es
layout(location=0) in vec2 aCorner;
layout(location=1) in vec3 iPos;
layout(location=2) in vec3 iCol;
layout(location=3) in vec2 iSizePhase;
uniform mat4 uViewProj;
uniform vec3 uEye;
uniform vec3 uCamRight;
uniform vec3 uCamUp;
uniform float uTime;
out vec2 vUv;
out vec3 vCol;
out float vInt;
out float vSoft;
void main() {
    vec3 toCam = normalize(uEye - iPos);
    float s = iSizePhase.x;
    // Avancé vers la caméra : le halo n'est pas coupé par la surface qui porte la lampe.
    vec3 c = iPos + toCam * min(0.6, s * 0.9);
    vec3 w = c + (uCamRight * aCorner.x + uCamUp * aCorner.y) * s;
    vUv = aCorner; vCol = iCol;
    float ph = iSizePhase.y;
    vSoft = ph < -1.5 ? 1.0 : 0.0;
    vInt = ph < -0.5 ? 1.0 : 0.3 + 0.7 * smoothstep(0.25, 0.75, 0.5 + 0.5 * sin(uTime * 4.0 - ph));
    gl_Position = uViewProj * vec4(w, 1.0);
}
"""

    const val LAMP_FS = """#version 300 es
precision mediump float;
in vec2 vUv;
in vec3 vCol;
in float vInt;
in float vSoft;
out vec4 frag;
void main() {
    float r2 = dot(vUv, vUv);
    if (r2 > 1.0) discard;
    float core = exp(-r2 * 28.0) * (1.0 - vSoft);
    float halo = exp(-r2 * 5.0) * (1.0 - r2) * (1.0 + vSoft * 0.6);
    vec3 c = vCol * (halo * 0.55 + core * 1.3) + vec3(1.0) * core * core * 0.9;
    frag = vec4(c * vInt, 1.0);
}
"""

    // ---------- Gros objets (lingot, billets, jeton, clé) : un par appel, position et rotation en uniformes ----------
    const val ITEM_VS = """#version 300 es
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
layout(location=2) in vec4 aColor;
uniform mat4 uViewProj;
uniform mat4 uLightViewProj;
uniform vec3 uPos;
uniform vec4 uRot;
out vec3 vWorld;
out vec3 vNormal;
out vec4 vColor;
out vec4 vShadow;
$QROT
void main() {
    vec3 w = qrot(uRot, aPos) + uPos;
    vWorld = w; vNormal = qrot(uRot, aNormal); vColor = aColor;
    vShadow = uLightViewProj * vec4(w, 1.0);
    gl_Position = uViewProj * vec4(w, 1.0);
}
"""

    /** vColor.a = matière : 0 mat (papier), 0,5 plastique brillant, 1 métal (reflets comme les pièces). */
    const val ITEM_FS = """#version 300 es
precision highp float;
precision highp sampler2DShadow;
in vec3 vWorld;
in vec3 vNormal;
in vec4 vColor;
in vec4 vShadow;
out vec4 frag;
$LIGHT
void main() {
    vec3 base = vColor.rgb;
    float mat = vColor.a;
    vec3 n = normalize(vNormal);
    vec3 v = normalize(uEye - vWorld);
    float sh = shadowAt(vShadow);
    vec3 dif, spc;
    lighting(vWorld, n, v, mat > 0.75 ? 90.0 : mix(12.0, 60.0, mat * 2.0), sh, dif, spc);
    vec3 col;
    if (mat > 0.75) {
        vec3 r = reflect(-v, n);
        float fres = 0.15 + 0.85 * pow(1.0 - max(dot(n, v), 0.0), 5.0);
        col = base * env(r) * mix(0.55, 1.0, sh) * 0.85 + base * dif * 0.35 + mix(base, vec3(1.0), fres) * spc * 2.2;
    } else {
        col = base * (ambientAt(vWorld, n) + dif * 0.9) + spc * mat * 1.2;
    }
    frag = vec4(finish(col), 1.0);
}
"""

    const val ITEM_DEPTH_VS = """#version 300 es
layout(location=0) in vec3 aPos;
uniform mat4 uLightViewProj;
uniform vec3 uPos;
uniform vec4 uRot;
$QROT
void main() { gl_Position = uLightViewProj * vec4(qrot(uRot, aPos) + uPos, 1.0); }
"""

    const val DEPTH_FS = """#version 300 es
precision mediump float;
void main() {}
"""
}
