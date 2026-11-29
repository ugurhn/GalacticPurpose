#version 150

in vec4 vertexColor;
in vec3 localPos;

uniform vec4 ColorModulator;
uniform float GameTime;

out vec4 fragColor;

void main() {
    vec4 color = vertexColor * ColorModulator;
    if (color.a <= 0.003) {
        discard;
    }
    // Relativistic plasma granulation & gravitational shimmer along accretion filaments
    float radial = length(localPos.xy);
    float ang = atan(localPos.y, localPos.x);
    float t = GameTime * 1200.0;
    float filament = 0.88 + 0.14 * sin(ang * 7.0 - radial * 0.72 - t * 1.8) * cos(radial * 0.45 + t * 0.9);
    vec3 plasma = color.rgb * filament;
    // Subtle hot-core spectral bloom toward golden-white on peak emission
    float luma = dot(plasma, vec3(0.299, 0.587, 0.114));
    plasma += vec3(0.08, 0.06, 0.03) * luma * luma;
    fragColor = vec4(min(plasma, vec3(1.0)), color.a);
}
