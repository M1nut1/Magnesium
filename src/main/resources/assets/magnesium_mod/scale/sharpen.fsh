#version 150 core
// Sharpening without halos, after RCAS from AMD FidelityFX Super Resolution 1.0
// Copyright (c) 2021 Advanced Micro Devices, Inc. - MIT License, see magnesium_licenses/README.txt

uniform sampler2D Source;
uniform float Sharpness;

out vec4 color;

void main() {
	ivec2 p = ivec2(gl_FragCoord.xy), last = textureSize(Source, 0) - 1;
	vec3 e = texelFetch(Source, p, 0).rgb;
	vec3 b = texelFetch(Source, ivec2(p.x, max(p.y - 1, 0)), 0).rgb, h = texelFetch(Source, ivec2(p.x, min(p.y + 1, last.y)), 0).rgb;
	vec3 d = texelFetch(Source, ivec2(max(p.x - 1, 0), p.y), 0).rgb, f = texelFetch(Source, ivec2(min(p.x + 1, last.x), p.y), 0).rgb;
	vec3 low = min(min(b, d), min(f, h)), high = max(max(b, d), max(f, h));
	vec3 hitLow = min(low, e) / max(4.0 * high, 1.0 / 32768.0), hitHigh = (1.0 - max(high, e)) / min(4.0 * low - 4.0, -1.0 / 32768.0);
	vec3 lobes = max(-hitLow, hitHigh);
	float lobe = clamp(max(lobes.r, max(lobes.g, lobes.b)), -0.1875, 0.0) * Sharpness;
	color = vec4((lobe * (b + d + f + h) + e) / (4.0 * lobe + 1.0), 1.0);
}
