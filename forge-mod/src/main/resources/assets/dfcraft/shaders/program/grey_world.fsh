#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D DiffuseDepthSampler;
uniform float Intensity;
in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec4 scene = texture(DiffuseSampler, texCoord);
    float depth = texture(DiffuseDepthSampler, texCoord).r;
    float amount = clamp(Intensity, 0.0, 1.0);
    float luminance = dot(scene.rgb, vec3(0.2126, 0.7152, 0.0722));
    vec3 grey = vec3(luminance);

    // The main target's far-plane pixels are the sky. Keep them untouched so
    // night-sky colours and brightness are not crushed by the world filter.
    float sky = step(0.99999, depth);
    // Частицы погоды (снег, пепел) висят в небе с собственной глубиной: раньше они попадали
    // под фильтр и превращались в чёрные квадраты. Пиксель, окружённый небом, не трогаем.
    vec2 px = 2.0 / vec2(textureSize(DiffuseDepthSampler, 0));
    float around = step(0.99999, texture(DiffuseDepthSampler, texCoord + vec2(px.x, 0.0)).r)
                 + step(0.99999, texture(DiffuseDepthSampler, texCoord - vec2(px.x, 0.0)).r)
                 + step(0.99999, texture(DiffuseDepthSampler, texCoord + vec2(0.0, px.y)).r)
                 + step(0.99999, texture(DiffuseDepthSampler, texCoord - vec2(0.0, px.y)).r);
    sky = max(sky, step(3.5, around));
    // Горизонт: далёкая суша/вода тонет в тумане цвета неба. Раньше фильтр красил этот пояс в
    // серый вместе с мёртвой «чёрной» полосой на стыке с небом. Теперь серость плавно сходит на нет
    // к дальней плоскости (depth 0.9997..0.9999 ≈ 125..250 блоков), а альфа всегда 1.0 — иначе прозрачные пиксели
    // неба при блите в main превращались в чёрный пояс.
    float horizonFade = 1.0 - smoothstep(0.9997, 0.9999, depth);
    float worldAmount = amount * (1.0 - sky) * horizonFade;
    // Не даём фильтру уходить глубже тёмно-серого: чистый чёрный в мире не нужен.
    vec3 lifted = max(grey, vec3(0.06)) ;
    vec3 outRgb = mix(scene.rgb, mix(grey, lifted, step(luminance, 0.02)), worldAmount);
    fragColor = vec4(outRgb, 1.0);
}
