#version 150

// Nexus enerji kesigi (anime tarzi): genis kavisli yay, icinde akan eflatun cizgiler, parlak dis kenar, isik halesi.
// Girdi (vertex rengi): R = tur (0 = Nexus Dalgasi, 1 = Nexus Slash), G = gorunurluk (acilis/kaybolma),
//                       B = guc (0..1.5 / 1.5), A = tohum.  UV0: x yanlara (0..1), y one (0) -> arkaya (1).

uniform float GameTime;

in vec4 vColor;
in vec2 vUV;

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
    for (int i = 0; i < 3; i++) {
        v += amp * vnoise(p);
        p = m * p;
        amp *= 0.5;
    }
    return v * 1.14;
}

void main() {
    float type = step(0.5, vColor.r);
    float visible = vColor.g;
    float power = vColor.b * 1.5;
    float seed = vColor.a;
    float t = GameTime * 1200.0;

    // yay uzayi (kenarlarda ve onde isik halesi icin pay birakilmis)
    vec2 q = vec2((vUV.x - 0.5) * 2.0 * 1.15, vUV.y * 1.25 - 0.12);
    float thick = mix(0.38, 0.52, type);
    float d1 = length(vec2(q.x, q.y - 1.0));
    float d2 = length(vec2(q.x, q.y - 1.0 - thick));
    float tip = 1.0 - smoothstep(0.55, 0.98, abs(q.x));            // uclara dogru incelir
    float body = (1.0 - smoothstep(0.965, 1.0, d1)) * smoothstep(0.985, 1.03, d2) * tip;
    float dep = clamp((1.0 - d1) / thick, 0.0, 1.0);               // 0 = dis kenar, 1 = ic

    // akan cizgiler (kenara paralel, one dogru kayar)
    float ph = atan(q.x, 1.0 - q.y + 0.0001);
    float s1 = fbm(vec2(ph * 4.0 + seed * 9.0, d1 * 22.0 - t * 9.0));
    float s2 = vnoise(vec2(ph * 2.0, d1 * 95.0 + seed * 20.0 - t * 16.0));
    float lines = smoothstep(0.52, 0.90, s2) * 0.7 + smoothstep(0.55, 0.85, s1) * 0.5;

    float edge = exp(-sq((d1 - 0.985) / 0.03)) * tip;
    float core = body * (0.30 + 0.70 * (1.0 - dep));
    float streak = lines * body * (0.45 + 0.35 * type);
    float halo = (d1 > 1.0 ? exp(-(d1 - 1.0) * 9.0) : 0.0) * tip * (1.0 - smoothstep(0.55, 1.05, q.y));

    vec3 cDeep = vec3(0.38, 0.12, 0.85);
    vec3 cMid = vec3(0.70, 0.35, 1.0);
    vec3 cWhite = vec3(1.0, 0.95, 1.0);
    vec3 col = mix(cDeep, cMid, 1.0 - dep);
    col = mix(col, cWhite, clamp(lines * 0.35 * (1.0 - dep) + type * 0.30 * sq(1.0 - dep), 0.0, 1.0));
    col *= 1.0 + power * 0.5;

    vec3 premul = col * (core * 0.8 + streak) + cWhite * edge * (0.9 + 0.5 * type) + cMid * halo * 0.5;
    float a = clamp(core * 0.8 + streak + edge * 1.2 + halo * 0.5, 0.0, 1.0);
    a = clamp(a * (1.0 + power * 0.25), 0.0, 1.0);

    vec3 rgb = premul / max(a, 0.001);
    fragColor = vec4(min(rgb, vec3(1.0)), a * visible);
}
