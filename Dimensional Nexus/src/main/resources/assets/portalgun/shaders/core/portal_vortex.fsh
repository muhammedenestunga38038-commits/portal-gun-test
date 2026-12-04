#version 150

// Dimensional Nexus portal girdabi: tamamen prosedurel, dokusuz.
// Girdi (vertex rengi): R = renk/mod (0 mor, 1 pembe, 2 mor+overdrive, 3 pembe+overdrive; /3),
//                       G = yasam (acilis/kapanis, 0..1), B = parlama (0..1.5 / 1.5), A = portal tohumu.
// UV0 = elips koordinati (kenar = 1), UV2 = paralaks kaymasi.

uniform float GameTime;

in vec4 vColor;
in vec2 vUV;
in vec2 vShift;

out vec4 fragColor;

float sq(float x) {
    return x * x;
}

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p) {
    float v = 0.0;
    float amp = 0.5;
    mat2 m = mat2(1.6, 1.2, -1.2, 1.6);
    for (int i = 0; i < 4; i++) {
        v += amp * vnoise(p);
        p = m * p;
        amp *= 0.5;
    }
    return v * 1.06;
}

// Bir derinlik katmani: spiral kollar + akan gurultu + enerji damarlari. xyz = renk, w = yogunluk
vec4 vortexLayer(vec2 q, float t, float dirSign, float seed, float scale, float twist, float boost,
                 vec3 cDark, vec3 cMid, vec3 cBright, vec3 cAcc) {
    float r = length(q) / scale + 0.0001;
    float ang = atan(q.y, q.x + 0.00001);
    float tw = ang + (1.0 - clamp(r, 0.0, 1.0)) * (3.2 + twist) + t * 0.55 * dirSign;
    vec2 dir = vec2(cos(tw), sin(tw));
    float flow = t * (0.9 + 0.6 * boost);
    float n1 = fbm(dir * 2.1 + vec2(r * 3.0 - flow, flow * 0.3 + seed * 10.0));
    float n2 = fbm(dir * 4.4 + vec2(-r * 5.0 - flow * 1.7, 3.1 + seed * 7.0));
    float arms = 0.5 + 0.5 * sin(tw * 3.0 + r * 7.0);
    float ridge = 1.0 - abs(2.0 * n1 - 1.0);
    ridge = ridge * ridge * ridge * ridge;
    float dens = clamp(0.30 * arms + 0.50 * n1 + 0.50 * n2 * ridge, 0.0, 1.0);
    vec3 col = mix(cDark, cMid, smoothstep(0.10, 0.70, dens));
    col = mix(col, cBright, smoothstep(0.55, 1.0, dens) * (0.35 + 0.65 * clamp(r, 0.0, 1.0)));
    col += cAcc * ridge * n2 * (0.45 + 0.35 * boost) * smoothstep(0.2, 0.9, r);
    col *= mix(0.55, 1.0, smoothstep(0.05, 0.9, r)); // tunel: merkeze dogru kararir
    return vec4(col, dens);
}

void main() {
    float id = floor(vColor.r * 3.0 + 0.5);
    float pk = mod(id, 2.0);          // 1 = pembe
    float boost = step(1.5, id);      // 1 = overdrive
    float life = vColor.g;
    float flashAmt = vColor.b * 1.5;
    float seed = vColor.a;
    float t = GameTime * 1200.0;      // saniye
    float dirSign = mix(1.0, -1.0, pk);

    vec3 cDark = mix(vec3(0.03, 0.0, 0.11), vec3(0.11, 0.0, 0.08), pk);
    vec3 cMid = mix(vec3(0.42, 0.16, 0.90), vec3(0.82, 0.16, 0.65), pk);
    vec3 cBright = mix(vec3(0.75, 0.48, 1.0), vec3(1.0, 0.60, 0.90), pk);
    vec3 cAcc = mix(vec3(0.95, 0.85, 1.0), vec3(1.0, 0.88, 0.96), pk);

    vec2 p = vUV;
    float rp = length(p);
    float twist = (1.0 - life) * 4.0; // acilis/kapanista girdap sikisir

    // iki derinlik katmani (uzak: yavas, koyu, cok kayar; yakin: ters yonde, daha parlak)
    vec4 layerFar = vortexLayer(p - vShift * 0.50, t * 0.7, dirSign, seed, 1.0, twist, boost,
                                cDark, cMid, cBright, cAcc);
    vec4 layerNear = vortexLayer(p - vShift * 0.18, t, -dirSign, seed + 0.37, 0.85, twist, boost,
                                 cDark, cMid, cBright, cAcc);
    vec3 col = layerFar.rgb * 0.75;
    col = mix(col, layerNear.rgb * 1.1, smoothstep(0.25, 0.75, layerNear.w) * 0.6);

    // kara delik cekirdegi + parlayan halka
    vec2 pc = p - vShift * 0.30;
    float rc = length(pc);
    float hole = 1.0 - smoothstep(0.07, 0.15, rc);
    float acc = exp(-sq((rc - 0.19) / 0.035));
    col = mix(col, vec3(0.004, 0.0, 0.02), hole);
    col += cAcc * acc * (1.1 + 0.5 * sin(t * 5.0 + seed * 20.0)) * 0.9;
    col += cMid * exp(-rc * 5.0) * 0.35;

    // yildizlar
    vec2 sg = p * 16.0 + seed * 40.0;
    float sh = hash21(floor(sg));
    vec2 sf = fract(sg) - 0.5;
    float star = step(0.93 - 0.03 * boost, sh) * exp(-dot(sf, sf) * 50.0) * (0.5 + 0.5 * sin(t * 4.0 + sh * 60.0));
    col += cAcc * star * smoothstep(0.25, 0.5, rp) * (1.0 - smoothstep(0.8, 1.0, rp));

    // kenar halkasi: akan enerji + dis isik halesi + ic parilti
    float ringD = rp - 0.93;
    float ra = atan(p.y, p.x + 0.00001) + t * 0.8 * dirSign;
    float rimFlow = 0.55 + 0.45 * fbm(vec2(cos(ra), sin(ra)) * 3.0 + vec2(t * 1.2, seed * 7.0));
    float rim = exp(-sq(ringD / 0.035)) * rimFlow * (1.4 + 0.5 * boost);
    float outer = ringD > 0.0 ? exp(-ringD * 8.0) * (1.0 - smoothstep(0.98, 1.22, rp)) : 0.0;
    float innerGlow = ringD < 0.0 ? exp(ringD * 9.0) : 0.0;
    col += cMid * innerGlow * 0.5;

    float inside = 1.0 - smoothstep(0.90, 0.97, rp);
    vec3 premul = col * inside * 0.96 + cBright * rim + cMid * outer * 0.55;
    float a = clamp(inside * 0.96 + rim + outer * 0.55, 0.0, 1.0);

    // acilis/kapanis parlamasi
    premul *= 1.0 + flashAmt * 0.6;
    premul += cAcc * flashAmt * (rim * 0.6 + outer * 0.4);
    a = clamp(a + flashAmt * 0.12 * (rim + outer), 0.0, 1.0);

    vec3 rgb = premul / max(a, 0.001);
    float fade = smoothstep(0.0, 0.25, life);
    fragColor = vec4(min(rgb, vec3(1.0)), a * fade);
}
