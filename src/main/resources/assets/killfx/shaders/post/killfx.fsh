#version 330

#moj_import <minecraft:globals.glsl>

uniform sampler2D InSampler;

in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform KillFxConfig {
    vec4 Tint;   // rgb, сила окраски
    vec4 Params; // режим, сила, аберрация, виньетка
};

out vec4 fragColor;

void main() {
    int mode = int(Params.x + 0.5);
    float k = Params.y;
    float time = GameTime * 1200.0; // секунды
    float aspect = OutSize.x / OutSize.y;
    vec2 uv = texCoord;
    vec2 d = (uv - 0.5) * vec2(aspect, 1.0);
    float r = length(d);

    if (mode == 1) {        // волны (Жнец)
        uv += vec2(sin(uv.y * 24.0 + time * 4.0), cos(uv.x * 18.0 + time * 3.0)) * 0.006 * k;
    } else if (mode == 2) { // марево (Титан)
        uv.x += sin(uv.y * 70.0 - time * 14.0) * 0.005 * k * (1.0 - uv.y);
    } else if (mode == 3) { // чёрная дыра: линзирование и закручивание
        float pull = 0.035 * k / (r * r + 0.06);
        float a = pull * 2.5;
        vec2 q = mat2(cos(a), sin(a), -sin(a), cos(a)) * d * max(0.0, 1.0 - pull * 0.6);
        uv = q / vec2(aspect, 1.0) + 0.5;
    }

    vec2 shift = (uv - 0.5) * Params.z;
    vec3 c = vec3(texture(InSampler, uv + shift).r, texture(InSampler, uv).g, texture(InSampler, uv - shift).b);

    if (mode == 4) {        // лучи света (Король, Серафим)
        vec3 acc = vec3(0.0);
        for (int i = 1; i <= 16; i++) {
            vec3 s = texture(InSampler, mix(uv, vec2(0.5, 0.62), float(i) / 22.0)).rgb;
            acc += max(s - 0.6, 0.0) * (1.0 - float(i) / 17.0);
        }
        c += acc * 0.35 * k;
    }

    float luma = dot(c, vec3(0.299, 0.587, 0.114));
    if (mode == 1) c = mix(c, vec3(luma), 0.7 * min(k, 1.0));
    c = mix(c, Tint.rgb * (luma * 1.5 + 0.15), Tint.a);
    c *= 1.0 - Params.w * smoothstep(0.35, 1.05, r);
    if (mode == 2) c += vec3(0.8, 0.2, 0.0) * k * pow(1.0 - texCoord.y, 3.0) * (0.35 + 0.15 * sin(time * 9.0 + texCoord.x * 30.0));
    if (mode == 3) {
        float hole = 0.07 * k;
        c *= smoothstep(hole, hole + 0.02, r);
        float rim = (r - hole - 0.035) * 45.0;
        c += vec3(1.0, 0.75, 0.45) * k * exp(-rim * rim);
    }
    fragColor = vec4(c, 1.0);
}
