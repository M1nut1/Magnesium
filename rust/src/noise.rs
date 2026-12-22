//! Il rumore con cui Minecraft genera i mondi. Le ottave si calcolano a gruppi di quattro, ma ogni singola
//! operazione e il loro ordine sono quelli di Java: lo stesso seme da' lo stesso mondo, bit per bit.

use super::{Class, Env};
use core::array::from_fn;
#[cfg(target_arch = "x86_64")]
use core::sync::atomic::{AtomicU8, Ordering};

/// Un'ottava, nell'ordine in cui Java la scrive: 256 byte, poi sei f64.
#[repr(C)]
struct Octave {
    table: [u8; 256],
    offset: [f64; 3],
    /// Per quanto si moltiplicano le coordinate
    input: f64,
    amplitude: f64,
    value: f64,
}

/// SimplexNoise.GRADIENT
static GRADIENT: [[f64; 4]; 16] = [
    [1.0, 1.0, 0.0, 0.0], [-1.0, 1.0, 0.0, 0.0], [1.0, -1.0, 0.0, 0.0], [-1.0, -1.0, 0.0, 0.0],
    [1.0, 0.0, 1.0, 0.0], [-1.0, 0.0, 1.0, 0.0], [1.0, 0.0, -1.0, 0.0], [-1.0, 0.0, -1.0, 0.0],
    [0.0, 1.0, 1.0, 0.0], [0.0, -1.0, 1.0, 0.0], [0.0, 1.0, -1.0, 0.0], [0.0, -1.0, -1.0, 0.0],
    [1.0, 1.0, 0.0, 0.0], [0.0, -1.0, 1.0, 0.0], [-1.0, 1.0, 0.0, 0.0], [0.0, -1.0, -1.0, 0.0],
];

/// Mth.floor e Mth.lfloor: i valori in gioco stanno sempre in 32 bit.
#[inline(always)]
fn floor(v: f64) -> i32 {
    let i = unsafe { v.to_int_unchecked::<i32>() };
    i - (v < i as f64) as i32
}

/// PerlinNoise.wrap
#[inline(always)]
fn wrap(v: f64) -> f64 {
    v - floor(v / 3.3554432E7 + 0.5) as f64 * 3.3554432E7
}

#[inline(always)]
fn smoothstep(v: f64) -> f64 {
    v * v * v * (v * (v * 6.0 - 15.0) + 10.0)
}

#[inline(always)]
fn lerp(t: f64, a: f64, b: f64) -> f64 {
    a + t * (b - a)
}

/// ImprovedNoise.noise per N ottave vicine in memoria. `smear`: yScale e yMax, solo per il rumore "blended".
#[inline(always)]
unsafe fn octaves<const N: usize, const SMEAR: bool>(
    first: *const Octave, x: &[f64; N], y: &[f64; N], z: &[f64; N], smear: [&[f64; N]; 2],
) -> [f64; N] {
    unsafe {
        // Solo vettori piccoli, senza tabelle da azzerare o copiare: memset e memcpy qui su Windows non ci sono
        let whole = |v: &[f64; N], axis: usize| -> ([i32; N], [f64; N]) {
            let moved: [f64; N] = from_fn(|i| v[i] + (*first.add(i)).offset[axis]);
            let cell: [i32; N] = from_fn(|i| floor(moved[i]));
            (cell, from_fn(|i| moved[i] - cell[i] as f64))
        };
        let (cell_x, ax) = whole(x, 0);
        let (cell_y, ay) = whole(y, 1);
        let (cell_z, az) = whole(z, 2);
        // Quale pendenza c'e' in ognuno degli 8 angoli, un byte l'uno
        let corners: [u64; N] = from_fn(|i| {
            let table = &(*first.add(i)).table;
            let p = |v: i32| table[(v & 255) as usize] as i32;
            let (a, b) = (p(cell_x[i]), p(cell_x[i] + 1));
            let (cy, cz) = (cell_y[i], cell_z[i]);
            let (c0, c1, c2, c3) = (p(a + cy) + cz, p(b + cy) + cz, p(a + cy + 1) + cz, p(b + cy + 1) + cz);
            let pick = |v: i32, place: u32| ((p(v) & 15) as u64) << place * 8;
            pick(c0, 0) | pick(c1, 1) | pick(c2, 2) | pick(c3, 3)
                | pick(c0 + 1, 4) | pick(c1 + 1, 5) | pick(c2 + 1, 6) | pick(c3 + 1, 7)
        });
        let low: [f64; N] = from_fn(|i| {
            if SMEAR {
                let (scale, most) = (smear[0][i], smear[1][i]);
                if scale != 0.0 {
                    let d = if most >= 0.0 && most < ay[i] { most } else { ay[i] };
                    return ay[i] - floor(d / scale + 1.0E-7f32 as f64) as f64 * scale;
                }
            }
            ay[i]
        });
        let dot = |c: u32| -> [f64; N] {
            let (dx, dy, dz) = ((c & 1) as f64, (c >> 1 & 1) as f64, (c >> 2) as f64);
            let slope = |i: usize| &GRADIENT[(corners[i] >> c * 8 & 15) as usize];
            let gx: [f64; N] = from_fn(|i| slope(i)[0]);
            let gy: [f64; N] = from_fn(|i| slope(i)[1]);
            let gz: [f64; N] = from_fn(|i| slope(i)[2]);
            from_fn(|i| gx[i] * (ax[i] - dx) + gy[i] * (low[i] - dy) + gz[i] * (az[i] - dz))
        };
        let fade = |v: &[f64; N]| -> [f64; N] { from_fn(|i| smoothstep(v[i])) };
        let mix = |t: &[f64; N], a: [f64; N], b: [f64; N]| -> [f64; N] { from_fn(|i| lerp(t[i], a[i], b[i])) };
        let (fx, fy, fz) = (fade(&ax), fade(&ay), fade(&az));
        let near = mix(&fy, mix(&fx, dot(0), dot(1)), mix(&fx, dot(2), dot(3)));
        let far = mix(&fy, mix(&fx, dot(4), dot(5)), mix(&fx, dot(6), dot(7)));
        mix(&fz, near, far)
    }
}

/// Le stesse operazioni di `octaves`, quattro ottave per istruzione. Le pendenze valgono solo -1, 0 e 1:
/// stanno in tabelle da 16 byte, e una sola istruzione le cerca tutte e 32 insieme.
#[cfg(target_arch = "x86_64")]
#[target_feature(enable = "avx2")]
unsafe fn octaves_avx2<const SMEAR: bool>(
    first: *const Octave, x: &[f64; 4], y: &[f64; 4], z: &[f64; 4], smear: [&[f64; 4]; 2],
) -> [f64; 4] {
    use core::arch::x86_64::*;
    unsafe {
        let one = _mm256_set1_pd(1.0);
        let floor = |v: __m256d| -> (__m128i, __m256d) {
            let down = _mm256_floor_pd(v);
            (_mm256_cvttpd_epi32(down), down)
        };
        let whole = |v: &[f64; 4], axis: usize| -> ([i32; 4], __m256d) {
            let o = |i: usize| (*first.add(i)).offset[axis];
            let moved = _mm256_add_pd(_mm256_loadu_pd(v.as_ptr()), _mm256_setr_pd(o(0), o(1), o(2), o(3)));
            let (cell, down) = floor(moved);
            (core::mem::transmute(cell), _mm256_sub_pd(moved, down))
        };
        let (cell_x, ax) = whole(x, 0);
        let (cell_y, ay) = whole(y, 1);
        let (cell_z, az) = whole(z, 2);
        let mut slopes = core::mem::MaybeUninit::<[u8; 32]>::uninit();
        let place = slopes.as_mut_ptr() as *mut u8;
        for i in 0..4 {
            let table = first.add(i) as *const u8;
            let p = |v: i32| *table.add((v & 255) as usize);
            let (a, b) = (p(cell_x[i]) as i32, p(cell_x[i] + 1) as i32);
            let (cy, cz) = (cell_y[i], cell_z[i]);
            let c = [p(a + cy) as i32 + cz, p(b + cy) as i32 + cz, p(a + cy + 1) as i32 + cz, p(b + cy + 1) as i32 + cz];
            for k in 0..4 {
                place.add(k * 4 + i).write(p(c[k]));
                place.add(16 + k * 4 + i).write(p(c[k] + 1));
            }
        }
        let slopes = _mm256_and_si256(_mm256_loadu_si256(place as *const __m256i), _mm256_set1_epi8(15));
        let look = |table: __m128i| -> [i32; 8] { core::mem::transmute(_mm256_shuffle_epi8(_mm256_broadcastsi128_si256(table), slopes)) };
        let gx = look(_mm_setr_epi8(1, -1, 1, -1, 1, -1, 1, -1, 0, 0, 0, 0, 1, 0, -1, 0));
        let gy = look(_mm_setr_epi8(1, 1, -1, -1, 0, 0, 0, 0, 1, -1, 1, -1, 1, -1, 1, -1));
        let gz = look(_mm_setr_epi8(0, 0, 0, 0, 1, 1, -1, -1, 1, 1, -1, -1, 0, 1, 0, -1));

        let low = if SMEAR {
            let (scale, most) = (_mm256_loadu_pd(smear[0].as_ptr()), _mm256_loadu_pd(smear[1].as_ptr()));
            let use_most = _mm256_and_pd(_mm256_cmp_pd::<_CMP_GE_OQ>(most, _mm256_setzero_pd()), _mm256_cmp_pd::<_CMP_LT_OQ>(most, ay));
            let d = _mm256_blendv_pd(ay, most, use_most);
            let steps = floor(_mm256_add_pd(_mm256_div_pd(d, scale), _mm256_set1_pd(1.0E-7f32 as f64))).1;
            let off = _mm256_mul_pd(steps, scale);
            let none = _mm256_cmp_pd::<_CMP_EQ_OQ>(scale, _mm256_setzero_pd());
            _mm256_sub_pd(ay, _mm256_blendv_pd(off, _mm256_setzero_pd(), none))
        } else {
            ay
        };
        let (xs, ys, zs) = ([ax, _mm256_sub_pd(ax, one)], [low, _mm256_sub_pd(low, one)], [az, _mm256_sub_pd(az, one)]);
        let dot = |c: usize| -> __m256d {
            let part = |g: &[i32; 8], v: __m256d| _mm256_mul_pd(_mm256_cvtepi32_pd(_mm_cvtepi8_epi32(_mm_cvtsi32_si128(g[c]))), v);
            _mm256_add_pd(_mm256_add_pd(part(&gx, xs[c & 1]), part(&gy, ys[c >> 1 & 1])), part(&gz, zs[c >> 2]))
        };
        let fade = |v: __m256d| {
            let inner = _mm256_add_pd(_mm256_mul_pd(v, _mm256_sub_pd(_mm256_mul_pd(v, _mm256_set1_pd(6.0)), _mm256_set1_pd(15.0))), _mm256_set1_pd(10.0));
            _mm256_mul_pd(_mm256_mul_pd(_mm256_mul_pd(v, v), v), inner)
        };
        let mix = |t: __m256d, a: __m256d, b: __m256d| _mm256_add_pd(a, _mm256_mul_pd(t, _mm256_sub_pd(b, a)));
        let (fx, fy, fz) = (fade(ax), fade(ay), fade(az));
        let near = mix(fy, mix(fx, dot(0), dot(1)), mix(fx, dot(2), dot(3)));
        let far = mix(fy, mix(fx, dot(4), dot(5)), mix(fx, dot(6), dot(7)));
        let mut out = core::mem::MaybeUninit::<[f64; 4]>::uninit();
        _mm256_storeu_pd(out.as_mut_ptr() as *mut f64, mix(fz, near, far));
        out.assume_init()
    }
}

/// Un gruppo di quattro, con le istruzioni migliori che ci sono.
#[inline(always)]
unsafe fn four<const SMEAR: bool, const WIDE: bool>(
    first: *const Octave, x: &[f64; 4], y: &[f64; 4], z: &[f64; 4], smear: [&[f64; 4]; 2],
) -> [f64; 4] {
    unsafe {
        #[cfg(target_arch = "x86_64")]
        if WIDE {
            return octaves_avx2::<SMEAR>(first, x, y, z, smear);
        }
        octaves::<4, SMEAR>(first, x, y, z, smear)
    }
}

/// NormalNoise.getValue. `noise`: f64 fattore, i32 ottave del primo, i32 in tutto, poi le ottave di entrambi di
/// seguito (nel secondo `input` comprende gia' lo scarto fra i due), piu' quelle vuote per arrivare a gruppi di 4.
#[inline(always)]
unsafe fn normal<const WIDE: bool>(noise: i64, x: f64, y: f64, z: f64) -> f64 {
    unsafe {
        let factor = *(noise as *const f64);
        let counts = (noise as *const i32).add(2);
        let (of_first, total) = (*counts as usize, *counts.add(1) as usize);
        let octaves = (noise as *const u8).add(16) as *const Octave;
        let (mut a, mut b) = (0.0, 0.0);
        let mut k = 0;
        while k < total {
            let first = octaves.add(k);
            let scaled = |v: f64| -> [f64; 4] { from_fn(|i| wrap(v * (*first.add(i)).input)) };
            let values = four::<false, WIDE>(first, &scaled(x), &scaled(y), &scaled(z), [&[0.0; 4]; 2]);
            for i in 0..4 {
                let octave = first.add(i);
                let part = (*octave).amplitude * values[i] * (*octave).value;
                if k + i < of_first { a += part } else { b += part }
            }
            k += 4;
        }
        (a + b) * factor
    }
}

/// Le ottave del rumore "blended" partono dalla piu' fine; `octave.input` vale 1, 1/2, 1/4...
#[inline(always)]
unsafe fn blended_sum<const WIDE: bool>(first: *const Octave, count: usize, x: f64, y: f64, z: f64, smear: f64) -> f64 {
    unsafe {
        let mut sum = 0.0;
        let mut k = 0;
        while k < count {
            let first = first.add(k);
            let scaled = |v: f64| -> [f64; 4] { from_fn(|i| v * (*first.add(i)).input) };
            let wrapped = |v: f64| -> [f64; 4] { from_fn(|i| wrap(v * (*first.add(i)).input)) };
            let noise = four::<true, WIDE>(first, &wrapped(x), &wrapped(y), &wrapped(z), [&scaled(smear), &scaled(y)]);
            for i in 0..4 {
                sum += noise[i] / (*first.add(i)).input;
            }
            k += 4;
        }
        sum
    }
}

/// BlendedNoise.compute. `noise`: 6 f64 (moltiplicatori xz e y, fattori xz e y, sbavatura, libero), poi 8 + 16 + 16 ottave.
#[inline(always)]
unsafe fn blended<const WIDE: bool>(noise: i64, x: i32, y: i32, z: i32) -> f64 {
    unsafe {
        let [by_xz, by_y, xz_factor, y_factor, smear_by, _] = *(noise as *const [f64; 6]);
        let first = (noise as *const u8).add(48) as *const Octave;
        let (x, y, z) = (x as f64 * by_xz, y as f64 * by_y, z as f64 * by_xz);
        let smear = by_y * smear_by;
        let main = blended_sum::<WIDE>(first, 8, x / xz_factor, y / y_factor, z / xz_factor, smear / y_factor);
        let mix = (main / 10.0 + 1.0) / 2.0;
        let low = if mix >= 1.0 { 0.0 } else { blended_sum::<WIDE>(first.add(8), 16, x, y, z, smear) };
        let high = if mix <= 0.0 { 0.0 } else { blended_sum::<WIDE>(first.add(24), 16, x, y, z, smear) };
        let (low, high) = (low / 512.0, high / 512.0);
        // Mth.clampedLerp
        (if mix < 0.0 { low } else if mix > 1.0 { high } else { lerp(mix, low, high) }) / 128.0
    }
}

#[cfg(target_arch = "x86_64")]
#[target_feature(enable = "avx2")]
unsafe fn normal_avx2(noise: i64, x: f64, y: f64, z: f64) -> f64 {
    unsafe { normal::<true>(noise, x, y, z) }
}

#[cfg(target_arch = "x86_64")]
#[target_feature(enable = "avx2")]
unsafe fn blended_avx2(noise: i64, x: i32, y: i32, z: i32) -> f64 {
    unsafe { blended::<true>(noise, x, y, z) }
}

/// 0 da controllare, 1 no, 2 si'. Conta anche che il sistema operativo salvi i registri larghi.
#[cfg(target_arch = "x86_64")]
static AVX2: AtomicU8 = AtomicU8::new(0);

#[cfg(target_arch = "x86_64")]
#[inline(always)]
fn has_avx2() -> bool {
    match AVX2.load(Ordering::Relaxed) {
        0 => detect(),
        found => found == 2,
    }
}

#[cfg(target_arch = "x86_64")]
#[cold]
fn detect() -> bool {
    use core::arch::x86_64::{__cpuid, __cpuid_count, _xgetbv};
    #[target_feature(enable = "xsave")]
    unsafe fn saved() -> u64 {
        unsafe { _xgetbv(0) }
    }
    #[allow(unused_unsafe)]
    let found = unsafe {
        __cpuid(0).eax >= 7
            && __cpuid(1).ecx >> 27 & 3 == 3
            && saved() & 6 == 6
            && __cpuid_count(7, 0).ebx >> 5 & 1 == 1
    };
    AVX2.store(1 + found as u8, Ordering::Relaxed);
    found
}

/// # Safety
/// `noise` e' un blocco preparato da NativeNoise.java.
#[no_mangle]
pub unsafe extern "system" fn Java_dev_magnesium_natives_Natives_normalNoise(
    _env: Env, _class: Class, noise: i64, x: f64, y: f64, z: f64,
) -> f64 {
    unsafe {
        #[cfg(target_arch = "x86_64")]
        if has_avx2() {
            return normal_avx2(noise, x, y, z);
        }
        normal::<false>(noise, x, y, z)
    }
}

/// # Safety
/// `noise` e' un blocco preparato da NativeNoise.java.
#[no_mangle]
pub unsafe extern "system" fn Java_dev_magnesium_natives_Natives_blendedNoise(
    _env: Env, _class: Class, noise: i64, x: i32, y: i32, z: i32,
) -> f64 {
    unsafe {
        #[cfg(target_arch = "x86_64")]
        if has_avx2() {
            return blended_avx2(noise, x, y, z);
        }
        blended::<false>(noise, x, y, z)
    }
}
