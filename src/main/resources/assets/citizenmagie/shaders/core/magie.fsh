#version 150

uniform sampler2D Sampler0;
uniform float Temps;
uniform float Jour;
uniform float Pose;
uniform float Puissance;
uniform float Approche;
uniform float Ouvre;
uniform float Mode;
uniform float Rayon;
uniform vec2 Taille;
uniform vec3 Joueur;
uniform vec3 Teinte;
uniform vec3 Coeur;
uniform vec4 Onde0;
uniform vec4 Onde1;
uniform vec4 Onde2;
uniform vec4 Onde3;

in vec2 bloc;
in vec3 local;
in vec3 vue;

out vec4 fragColor;

float hasard(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float bruit(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hasard(i), hasard(i + vec2(1.0, 0.0)), f.x), mix(hasard(i + vec2(0.0, 1.0)), hasard(i + vec2(1.0, 1.0)), f.x), f.y);
}

float nuage(vec2 p) {
    return bruit(p) * 0.55 + bruit(p * 2.1 + 7.0) * 0.3 + bruit(p * 4.3 + 3.0) * 0.15;
}

// x : trait de la rune, y : halo autour
vec2 rune(vec2 id, vec2 f) {
    float k = floor(hasard(id + 3.7) * 15.99);
    return textureLod(Sampler0, (vec2(mod(k, 4.0), floor(k / 4.0)) + clamp(f, 0.01, 0.99)) / 4.0, 0.0).rg;
}

float onde(vec4 o) {
    if (o.w > 4.0) return 0.0;
    float d = distance(vue, o.xyz);
    return exp(-abs(d - o.w * 5.0) * 2.4) * exp(-o.w * 1.1) + exp(-d * 2.0) * exp(-o.w * 3.0);
}

float brins(vec2 q) {
    float n = nuage(q * vec2(0.55, 0.4) + vec2(sin(Temps * 0.1) * 0.6, -Temps * 0.22));
    float m = nuage(q * 1.1 + vec2(Temps * 0.16, Temps * 0.1));
    return smoothstep(0.1, 0.0, abs(n - 0.5)) * 0.55 + smoothstep(0.06, 0.0, abs(m - 0.52)) * 0.25;
}

void main() {
    vec2 q = (floor(bloc * 16.0) + 0.5) / 16.0;
    float choc = onde(Onde0) + onde(Onde1) + onde(Onde2) + onde(Onde3);
    float presJoueur = distance(vue, Joueur);
    float visible = Approche > 0.5 ? 1.0 - smoothstep(4.0, 7.5, presJoueur) : 1.0;
    float voile = 0.0, trait = 0.0, front = 0.0, actif = 1.0;
    vec2 g = vec2(0.0);

    if (Mode < 1.5) {
        bool dome = Mode > 0.5;
        float filets = brins(q);
        // raccord invisible là où le dôme se referme
        if (dome) filets = mix(filets, brins(q - vec2(Taille.x, 0.0)), smoothstep(Taille.x - 3.0, Taille.x, q.x));
        float h = q.y / Taille.y;
        actif = step(h, Pose * 1.02);
        front = Pose < 1.0 ? exp(-abs(h - Pose) * Taille.y * 2.5) : 0.0;
        float bord;
        if (dome) {
            float face = abs(dot(normalize(local), normalize(vue)));
            bord = pow(1.0 - face, 2.2) * 0.8 + exp(-abs(q.y) * 1.7) * 0.8;
        } else {
            bord = exp(-min(min(q.x, Taille.x - q.x), min(q.y, Taille.y - q.y)) * 2.6);
        }
        voile = 0.13 + filets * 0.55 + bord * 0.75;
        vec2 id = floor(bloc / 1.5);
        float r = hasard(id);
        g = rune(id, fract(bloc / 1.5) * 1.24 - 0.12) * step(0.22, r) * (0.25 + 0.75 * pow(0.5 + 0.5 * sin(Temps * 0.8 + r * 40.0), 2.0));
        if (dome) g *= 1.0 - smoothstep(0.55, 0.7, h);
        if (Ouvre > 0.5) {
            actif *= smoothstep(1.1, 1.5, presJoueur);
            front += exp(-abs(presJoueur - 1.5) * 5.0) * 0.9;
        }
    } else if (Mode < 2.5) {
        // motif dessiné pour un rayon de 6, puis mis à l'échelle
        float ech = 6.0 / Rayon, ep = max(1.0, ech);
        vec2 p = (q - Taille * 0.5) * ech;
        float r = length(p);
        actif = step(r, Pose * 6.0);
        front = Pose < 1.0 ? exp(-abs(r - Pose * 6.0) * 3.0) : 0.0;
        trait = step(abs(r - 5.3), 0.07 * ep) + step(abs(r - 3.75), 0.05 * ep) + step(abs(r - 5.55), 0.035 * ep) + step(abs(r - 1.8), 0.04 * ep);
        float a = Temps * 0.12;
        vec2 z = mat2(cos(a), -sin(a), sin(a), cos(a)) * p;
        float t1 = max(z.y, abs(z.x) * 0.866 - z.y * 0.5);
        float t2 = max(-z.y, abs(z.x) * 0.866 + z.y * 0.5);
        trait += step(abs(t1 - 1.86), 0.05 * ep) + step(abs(t2 - 1.86), 0.05 * ep);
        vec2 P = (bloc - Taille * 0.5) * ech;
        float R = length(P), an = atan(P.y, P.x) / 6.2831853 + 0.5;
        float u = an * 20.0 - Temps * 0.25;
        g = rune(vec2(mod(floor(u), 20.0), 1.0), vec2(1.0 - fract(u), (R - 3.85) / 1.35)) * step(3.85, R) * step(R, 5.2);
        float w = an * 8.0 + Temps * 0.2;
        g += rune(vec2(mod(floor(w), 8.0), 9.0), vec2(1.0 - fract(w), (R - 0.75) / 0.95)) * step(0.75, R) * step(R, 1.7);
        voile = (0.1 + 0.25 * nuage(q * 0.8 + Temps * 0.15)) * smoothstep(5.6, 4.6, r) * visible;
        trait = min(trait, 1.5) * visible;
        g *= 0.75 + 0.25 * sin(Temps * 1.5);
    } else if (Mode < 3.5) {
        vec2 id = floor(bloc);
        float r = hasard(id + 1.3);
        actif = step(r, Pose * 1.05);
        g = rune(id, fract(bloc)) * step(0.42, r) * (0.45 + 0.55 * pow(0.5 + 0.5 * sin(Temps * 0.7 + r * 50.0), 2.0));
    } else {
        voile = pow(1.0 - q.y / Taille.y, 2.5) * (0.25 + 0.75 * bruit(vec2(q.x * 2.2, Temps * 0.5))) * 0.5 * visible;
        actif = clamp((Pose - 0.75) * 4.0, 0.0, 1.0);
        choc = 0.0;
    }

    if (Mode > 2.5) choc *= 0.0;
    g *= visible;
    vec3 c = Teinte * (voile + g.y * 0.85 + trait * 0.8 + choc * 0.75 + front)
           + Coeur * (g.x * 1.15 * (1.0 + choc * 2.5) + trait * 0.35 + choc * 0.35 + front * 1.2);
    float corps = clamp(voile * 0.55 + g.x * 0.9 + g.y * 0.45 + trait * 0.8 + choc * 0.4 + front * 0.7, 0.0, 1.0);
    float a = actif * Puissance;
    if (a <= 0.0) discard;
    fragColor = vec4(c * a, clamp(corps * mix(0.45, 1.0, Jour) * a, 0.0, 1.0));
}
