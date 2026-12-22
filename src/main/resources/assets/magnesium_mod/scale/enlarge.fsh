#version 150 core
// Edge adaptive enlargement, after EASU from AMD FidelityFX Super Resolution 1.0
// Copyright (c) 2021 Advanced Micro Devices, Inc. - MIT License, see magnesium_licenses/README.txt

uniform sampler2D Source;
uniform vec4 Scale; // small / big, small size

out vec4 color;

vec3 at(ivec2 p) {
	return texelFetch(Source, clamp(p, ivec2(0), ivec2(Scale.zw) - 1), 0).rgb;
}

float luma(vec3 c) {
	return dot(c, vec3(0.5, 1.0, 0.5));
}

//   a
// b c d
//   e
void edge(inout vec2 dir, inout float len, float w, float a, float b, float c, float d, float e) {
	vec2 range = max(vec2(max(abs(d - c), abs(c - b)), max(abs(e - c), abs(c - a))), vec2(1.0 / 32768.0));
	vec2 slope = vec2(d - b, e - a);
	vec2 amount = clamp(abs(slope) / range, 0.0, 1.0);
	dir += slope * w;
	len += dot(amount, amount) * w;
}

void tap(inout vec3 sum, inout float weights, vec2 offset, vec2 dir, vec2 len, float lobe, float limit, vec3 c) {
	vec2 v = vec2(dot(offset, dir), dot(offset, vec2(-dir.y, dir.x))) * len;
	float d2 = min(dot(v, v), limit);
	float base = 0.4 * d2 - 1.0, window = lobe * d2 - 1.0;
	base = 1.5625 * base * base - 0.5625;
	float w = base * window * window;
	sum += c * w;
	weights += w;
}

void main() {
	vec2 position = gl_FragCoord.xy * Scale.xy - 0.5;
	ivec2 p = ivec2(floor(position));
	vec2 f = position - vec2(p);
	//   b c
	// e f g h
	// i j k l
	//   n o
	vec3 b = at(p + ivec2(0, -1)), c = at(p + ivec2(1, -1));
	vec3 e = at(p + ivec2(-1, 0)), m = at(p), g = at(p + ivec2(1, 0)), h = at(p + ivec2(2, 0));
	vec3 i = at(p + ivec2(-1, 1)), j = at(p + ivec2(0, 1)), k = at(p + ivec2(1, 1)), l = at(p + ivec2(2, 1));
	vec3 n = at(p + ivec2(0, 2)), o = at(p + ivec2(1, 2));
	float lb = luma(b), lc = luma(c), le = luma(e), lm = luma(m), lg = luma(g), lh = luma(h);
	float li = luma(i), lj = luma(j), lk = luma(k), ll = luma(l), ln = luma(n), lo = luma(o);

	vec2 dir = vec2(0.0);
	float len = 0.0;
	edge(dir, len, (1.0 - f.x) * (1.0 - f.y), lb, le, lm, lg, lj);
	edge(dir, len, f.x * (1.0 - f.y), lc, lm, lg, lh, lk);
	edge(dir, len, (1.0 - f.x) * f.y, lm, li, lj, lk, ln);
	edge(dir, len, f.x * f.y, lg, lj, lk, ll, lo);

	float size = dot(dir, dir);
	dir = size < 1.0 / 32768.0 ? vec2(1.0, 0.0) : dir * inversesqrt(size);
	len = 0.25 * len * len;
	float stretch = 1.0 / max(abs(dir.x), abs(dir.y));
	vec2 len2 = vec2(1.0 + (stretch - 1.0) * len, 1.0 - 0.5 * len);
	float lobe = 0.5 - 0.29 * len, limit = 1.0 / lobe;

	vec3 sum = vec3(0.0);
	float weights = 0.0;
	tap(sum, weights, vec2(0.0, -1.0) - f, dir, len2, lobe, limit, b);
	tap(sum, weights, vec2(1.0, -1.0) - f, dir, len2, lobe, limit, c);
	tap(sum, weights, vec2(-1.0, 1.0) - f, dir, len2, lobe, limit, i);
	tap(sum, weights, vec2(0.0, 1.0) - f, dir, len2, lobe, limit, j);
	tap(sum, weights, -f, dir, len2, lobe, limit, m);
	tap(sum, weights, vec2(-1.0, 0.0) - f, dir, len2, lobe, limit, e);
	tap(sum, weights, vec2(1.0, 1.0) - f, dir, len2, lobe, limit, k);
	tap(sum, weights, vec2(2.0, 1.0) - f, dir, len2, lobe, limit, l);
	tap(sum, weights, vec2(2.0, 0.0) - f, dir, len2, lobe, limit, h);
	tap(sum, weights, vec2(1.0, 0.0) - f, dir, len2, lobe, limit, g);
	tap(sum, weights, vec2(1.0, 2.0) - f, dir, len2, lobe, limit, o);
	tap(sum, weights, vec2(0.0, 2.0) - f, dir, len2, lobe, limit, n);
	color = vec4(clamp(sum / weights, min(min(m, g), min(j, k)), max(max(m, g), max(j, k))), 1.0);
}
