#version 150

// Остановленное время Сандевистана: вся картинка (включая небо) уходит в холодный серый,
// чуть добавляется контраст и виньетка по краям. Intensity 0..1 — плавный вход в эффект.
uniform sampler2D DiffuseSampler;
uniform float Intensity;
in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec4 scene = texture(DiffuseSampler, texCoord);
    float amount = clamp(Intensity, 0.0, 1.0);
    float luminance = dot(scene.rgb, vec3(0.2126, 0.7152, 0.0722));
    vec3 grey = vec3((luminance - 0.5) * 1.1 + 0.5);
    grey *= vec3(0.96, 0.99, 1.03);
    vec2 centered = texCoord - 0.5;
    float vignette = 1.0 - dot(centered, centered) * 0.9 * amount;
    fragColor = vec4(mix(scene.rgb, grey * vignette, amount), 1.0);
}
