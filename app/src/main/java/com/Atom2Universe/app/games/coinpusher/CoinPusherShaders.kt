package com.Atom2Universe.app.games.coinpusher

/** Shaders GLSL ES 3.0 du coin pusher. Les pièces sont dessinées toutes ensemble (instancing). */
object CoinPusherShaders {

    private const val QROT = """
vec3 qrot(vec4 q, vec3 v) { return v + 2.0 * cross(q.xyz, cross(q.xyz, v) + q.w * v); }
"""

    /** Jeton (type 3) : pièce agrandie (mêmes rapports que CoinDims.CHIP_*). */
    private const val CHIP_SCALE = """
vec3 chipScale(float t) { return t > 2.5 ? vec3(1.2, 1.25, 1.2) : vec3(1.0); }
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
uniform vec3 uEye;
uniform vec3 uLightDir;
uniform float uRadius;
uniform sampler2DShadow uShadowMap;
uniform float uShadowTexel;
out vec4 frag;
$QROT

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

vec3 env(vec3 r) {
    vec3 c = mix(vec3(0.05, 0.06, 0.09), vec3(0.95, 0.92, 0.85), smoothstep(-0.25, 0.85, r.y));
    c += vec3(1.2, 1.1, 0.95) * pow(max(dot(r, normalize(vec3(0.5, 0.75, -0.45))), 0.0), 30.0);
    c += vec3(0.25, 0.9, 0.9) * 0.5 * pow(max(dot(r, normalize(vec3(-0.9, 0.25, 0.1))), 0.0), 12.0);
    return c;
}

float shadowAt(vec4 s) {
    vec3 p = s.xyz / s.w * 0.5 + 0.5;
    if (p.x < 0.0 || p.x > 1.0 || p.y < 0.0 || p.y > 1.0) return 1.0;
    p.z -= 0.0015;
    float t = uShadowTexel;
    float v = texture(uShadowMap, p + vec3(-t, -t, 0.0)) + texture(uShadowMap, p + vec3(t, -t, 0.0))
            + texture(uShadowMap, p + vec3(-t, t, 0.0)) + texture(uShadowMap, p + vec3(t, t, 0.0));
    return v * 0.25;
}

void main() {
    if (vType > 2.5) {
        // Jeton de casino : plastique violet, créneaux blancs sur le bord du dessus et sur la tranche.
        vec3 cn = normalize(vLocalN);
        float a = atan(vLocal.z, vLocal.x);
        bool block = fract(a * 4.0 / 3.14159265) < 0.5;
        vec3 purple = vec3(0.46, 0.13, 0.66);
        vec3 white = vec3(0.95, 0.94, 0.97);
        vec3 cb = purple;
        if (abs(cn.y) > 0.5) {
            float rr = length(vLocal.xz) / uRadius;
            if (rr > 0.68 && rr < 0.92 && block) cb = white;
            if (rr > 0.45 && rr < 0.51) cb = white;
        } else if (block) cb = white;
        vec3 wn = normalize(qrot(vRot, cn));
        vec3 v = normalize(uEye - vWorld);
        vec3 l = normalize(uLightDir);
        float sh = shadowAt(vShadow);
        float diff = max(dot(wn, l), 0.0);
        float spec = pow(max(dot(wn, normalize(l + v)), 0.0), 50.0);
        vec3 col = cb * (0.3 + 0.8 * diff * sh) + vec3(0.6) * spec * sh;
        col = col / (1.0 + col * 0.22);
        frag = vec4(col, 1.0);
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
    vec3 v = normalize(uEye - vWorld);
    vec3 l = normalize(uLightDir);
    vec3 hv = normalize(l + v);
    float sh = shadowAt(vShadow);
    float diff = max(dot(wn, l), 0.0);
    float spec = pow(max(dot(wn, hv), 0.0), 90.0);
    vec3 r = reflect(-v, wn);
    float fres = 0.15 + 0.85 * pow(1.0 - max(dot(wn, v), 0.0), 5.0);
    vec3 col = base * env(r) * mix(0.55, 1.0, sh) * 0.85;
    col += base * diff * 0.35 * sh;
    col += mix(base, vec3(1.0), fres) * spec * 2.2 * sh;
    col *= ao;
    col = col / (1.0 + col * 0.22);
    frag = vec4(col, 1.0);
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

    // ---------- Boîtes (machine, pousseurs) ----------
    const val BOX_VS = """#version 300 es
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
layout(location=2) in vec4 aColor;
uniform mat4 uViewProj;
uniform mat4 uLightViewProj;
uniform vec3 uOrigin;
uniform vec3 uOffset;
uniform float uAngle;
out vec3 vWorld;
out vec3 vNormal;
out vec4 vColor;
out vec4 vShadow;
vec3 rotY(vec3 v, float a) { float c = cos(a), s = sin(a); return vec3(c * v.x + s * v.z, v.y, -s * v.x + c * v.z); }
void main() {
    vec3 w = rotY(aPos - uOrigin, uAngle) + uOrigin + uOffset;
    vWorld = w; vNormal = rotY(aNormal, uAngle); vColor = aColor;
    vShadow = uLightViewProj * vec4(w, 1.0);
    gl_Position = uViewProj * vec4(w, 1.0);
}
"""

    const val BOX_FS = """#version 300 es
precision highp float;
precision highp sampler2DShadow;
in vec3 vWorld;
in vec3 vNormal;
in vec4 vColor;
in vec4 vShadow;
uniform vec3 uEye;
uniform vec3 uLightDir;
uniform sampler2DShadow uShadowMap;
uniform float uShadowTexel;
uniform float uTime;
uniform float uAlpha;
out vec4 frag;
float shadowAt(vec4 s) {
    vec3 p = s.xyz / s.w * 0.5 + 0.5;
    if (p.x < 0.0 || p.x > 1.0 || p.y < 0.0 || p.y > 1.0) return 1.0;
    p.z -= 0.002;
    float t = uShadowTexel;
    float v = texture(uShadowMap, p + vec3(-t, -t, 0.0)) + texture(uShadowMap, p + vec3(t, -t, 0.0))
            + texture(uShadowMap, p + vec3(-t, t, 0.0)) + texture(uShadowMap, p + vec3(t, t, 0.0));
    return v * 0.25;
}
void main() {
    vec3 base = vColor.rgb;
    float glow = vColor.a;
    if (glow > 0.01) {
        float pulse = 0.85 + 0.15 * sin(uTime * 3.0 + vWorld.z * 0.9);
        frag = vec4(base * (1.1 + glow * 0.4) * pulse, 1.0);
        return;
    }
    vec3 n = normalize(vNormal);
    vec3 l = normalize(uLightDir);
    vec3 v = normalize(uEye - vWorld);
    float sh = shadowAt(vShadow);
    float diff = max(dot(n, l), 0.0);
    float spec = pow(max(dot(n, normalize(l + v)), 0.0), 40.0);
    // Plateau : léger quadrillage brossé.
    if (n.y > 0.9 && vWorld.y < 0.05) {
        vec2 g = abs(fract(vWorld.xz * 0.5) - 0.5);
        base *= 0.92 + 0.08 * smoothstep(0.47, 0.5, max(g.x, g.y));
    }
    if (uAlpha < 0.99) {
        // Vitre : reflets en biais et brillance, le reste laisse voir à travers.
        float streak = smoothstep(0.42, 0.5, abs(fract((vWorld.x + vWorld.y * 0.8) * 0.09) - 0.5));
        float fres = pow(1.0 - abs(dot(n, v)), 3.0);
        vec3 gc = base * 0.6 + vec3(1.0) * (spec * 1.5 + streak * 0.35);
        frag = vec4(gc, clamp(uAlpha + streak * 0.18 + fres * 0.35 + spec * 0.5, 0.0, 0.85));
        return;
    }
    vec3 col = base * (0.32 + 0.8 * diff * sh) + vec3(0.35) * spec * sh;
    col = col / (1.0 + col * 0.22);
    frag = vec4(col, 1.0);
}
"""

    const val BOX_DEPTH_VS = """#version 300 es
layout(location=0) in vec3 aPos;
uniform mat4 uLightViewProj;
uniform vec3 uOrigin;
uniform vec3 uOffset;
uniform float uAngle;
vec3 rotY(vec3 v, float a) { float c = cos(a), s = sin(a); return vec3(c * v.x + s * v.z, v.y, -s * v.x + c * v.z); }
void main() { gl_Position = uLightViewProj * vec4(rotY(aPos - uOrigin, uAngle) + uOrigin + uOffset, 1.0); }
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
uniform vec3 uEye;
uniform vec3 uLightDir;
uniform sampler2DShadow uShadowMap;
uniform float uShadowTexel;
out vec4 frag;
vec3 env(vec3 r) {
    vec3 c = mix(vec3(0.05, 0.06, 0.09), vec3(0.95, 0.92, 0.85), smoothstep(-0.25, 0.85, r.y));
    c += vec3(1.2, 1.1, 0.95) * pow(max(dot(r, normalize(vec3(0.5, 0.75, -0.45))), 0.0), 30.0);
    c += vec3(0.25, 0.9, 0.9) * 0.5 * pow(max(dot(r, normalize(vec3(-0.9, 0.25, 0.1))), 0.0), 12.0);
    return c;
}
float shadowAt(vec4 s) {
    vec3 p = s.xyz / s.w * 0.5 + 0.5;
    if (p.x < 0.0 || p.x > 1.0 || p.y < 0.0 || p.y > 1.0) return 1.0;
    p.z -= 0.002;
    float t = uShadowTexel;
    float v = texture(uShadowMap, p + vec3(-t, -t, 0.0)) + texture(uShadowMap, p + vec3(t, -t, 0.0))
            + texture(uShadowMap, p + vec3(-t, t, 0.0)) + texture(uShadowMap, p + vec3(t, t, 0.0));
    return v * 0.25;
}
void main() {
    vec3 base = vColor.rgb;
    float mat = vColor.a;
    vec3 n = normalize(vNormal);
    vec3 l = normalize(uLightDir);
    vec3 v = normalize(uEye - vWorld);
    float sh = shadowAt(vShadow);
    float diff = max(dot(n, l), 0.0);
    vec3 col;
    if (mat > 0.75) {
        vec3 r = reflect(-v, n);
        float spec = pow(max(dot(n, normalize(l + v)), 0.0), 90.0);
        float fres = 0.15 + 0.85 * pow(1.0 - max(dot(n, v), 0.0), 5.0);
        col = base * env(r) * mix(0.55, 1.0, sh) * 0.85 + base * diff * 0.35 * sh
            + mix(base, vec3(1.0), fres) * spec * 2.2 * sh;
    } else {
        float spec = pow(max(dot(n, normalize(l + v)), 0.0), mix(12.0, 60.0, mat * 2.0));
        col = base * (0.3 + 0.8 * diff * sh) + vec3(1.0) * spec * sh * mat * 1.2;
    }
    col = col / (1.0 + col * 0.22);
    frag = vec4(col, 1.0);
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
