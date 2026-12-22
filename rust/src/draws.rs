//! Prepara i comandi di disegno del terreno a partire da una tabella tenuta aggiornata da Java (SectionTable.java).

use super::{Class, Env};

/// Uno strato di una sezione. `region` -1: non c'e'. `starts`: inizio di ogni gruppo di facce, in quad.
#[repr(C)]
#[derive(Clone, Copy)]
struct Mesh {
    region: i32,
    vertex: i32,
    starts: [i32; 8],
    planes: [f32; 7],
}

const LAYERS: usize = 4;

/// Quali gruppi di facce si possono vedere da qui: un bit per gruppo.
#[inline(always)]
unsafe fn visible_groups(mesh: &Mesh, x: f32, y: f32, z: f32, margin: f32) -> u32 {
    let p = &mesh.planes;
    let mut mask = 1 << 4;
    mask |= (y - margin < p[0]) as u32;
    mask |= ((x - margin < p[1]) as u32) << 1;
    mask |= ((z - margin < p[2]) as u32) << 2;
    mask |= ((y + margin > p[3]) as u32) << 3;
    mask |= ((z + margin > p[5]) as u32) << 5;
    mask |= ((x + margin > p[6]) as u32) << 6;
    mask
}

/// Chiama `emit(primo quad, quanti)` per ogni tratto continuo di gruppi visibili.
#[inline(always)]
unsafe fn runs(mesh: &Mesh, mask: u32, mut emit: impl FnMut(i32, i32)) {
    let (mut from, mut to) = (0, 0);
    let mut i = 0;
    while i < 7 {
        let (start, end) = (mesh.starts[i], mesh.starts[i + 1]);
        if start != end && mask >> i & 1 != 0 {
            if to != start {
                if to > from {
                    emit(from, to - from);
                }
                from = start;
            }
            to = end;
        }
        i += 1;
    }
    if to > from {
        emit(from, to - from);
    }
}

/// Comandi indiretti (5 i32 l'uno) per uno strato opaco, raggruppati per regione nell'ordine in cui le regioni
/// compaiono in `slots`, che e' da vicino a lontano.
///
/// `camera`: x, y, z, margine, in f64. `regions`: x, y, z dell'origine in i32. `work`: spazio per `region_count` * 3
/// + `count` i32, di cui i primi `region_count` a zero; vengono riazzerati prima di uscire.
/// `batches` riceve regione, primo comando, quanti. `result`: comandi totali, gruppi, quad del comando piu' grande.
///
/// # Safety
/// Tutti gli indirizzi devono essere validi; `out` deve avere posto per 4 comandi per sezione.
#[no_mangle]
pub unsafe extern "system" fn Java_dev_magnesium_natives_Natives_buildDraws(
    _env: Env, _class: Class, meshes: i64, slots: i64, count: i32, layer: i32, camera: i64, regions: i64, region_count: i32,
    work: i64, out: i64, batches: i64, result: i64,
) {
    unsafe {
        let meshes = (meshes as *const Mesh).add(layer as usize);
        let slots = slots as *const i32;
        let count = count as usize;
        let [cx, cy, cz, margin] = (camera as *const [f64; 4]).read_unaligned();
        let regions = regions as *const [i32; 3];
        let n = region_count as usize;
        let counts = work as *mut i32;
        let next = counts.add(n);
        let order = next.add(n);
        let masks = order.add(n);
        let out = out as *mut [i32; 5];
        let batches = batches as *mut [i32; 3];

        let mut used = 0usize;
        for i in 0..count {
            let mesh = &*meshes.add(slots.add(i).read() as usize * LAYERS);
            if mesh.region < 0 {
                masks.add(i).write(0);
                continue;
            }
            let r = mesh.region as usize;
            let [x, y, z] = regions.add(r).read();
            let mask = visible_groups(mesh, (cx - x as f64) as f32, (cy - y as f64) as f32, (cz - z as f64) as f32, margin as f32);
            masks.add(i).write(mask as i32);
            let mut commands = 0;
            runs(mesh, mask, |_, _| commands += 1);
            if commands == 0 {
                masks.add(i).write(0);
                continue;
            }
            let c = counts.add(r);
            if c.read() == 0 {
                order.add(used).write(r as i32);
                used += 1;
            }
            c.write(c.read() + commands);
        }

        let mut total = 0;
        for i in 0..used {
            let r = order.add(i).read();
            let c = counts.add(r as usize).read();
            next.add(r as usize).write(total);
            batches.add(i).write([r, total, c]);
            total += c;
            counts.add(r as usize).write(0);
        }

        let mut most = 0;
        for i in 0..count {
            let mask = masks.add(i).read();
            if mask == 0 {
                continue;
            }
            let mesh = &*meshes.add(slots.add(i).read() as usize * LAYERS);
            let slot = next.add(mesh.region as usize);
            let mut at = slot.read();
            runs(mesh, mask as u32, |from, quads| {
                out.add(at as usize).write([quads * 6, 1, 0, mesh.vertex + from * 4, 0]);
                at += 1;
                most = if quads > most { quads } else { most };
            });
            slot.write(at);
        }
        (result as *mut [i32; 3]).write([total, used as i32, most]);
    }
}

/// Le sezioni che possono fare ombra dentro il volume dato.
///
/// `origins`: x, y, z in i32 per ogni posto della tabella. `filled`: i32, 0 = posto vuoto. `camera`: 3 f64.
/// `volume`: f32: distanza massima, distanza entro cui si vede comunque (-1 = mai), numero di piani,
/// quali `filled` scartare (i32: basta un bit in comune), poi i piani.
///
/// # Safety
/// `out` deve avere posto per `count` i32.
#[no_mangle]
pub unsafe extern "system" fn Java_dev_magnesium_natives_Natives_cullShadows(
    _env: Env, _class: Class, origins: i64, filled: i64, count: i32, camera: i64, volume: i64, out: i64,
) -> i32 {
    unsafe {
        let origins = origins as *const [i32; 3];
        let filled = filled as *const i32;
        let c = (camera as *const [f64; 3]).read_unaligned();
        let [outer, inner, planes, _] = (volume as *const [f32; 4]).read_unaligned();
        let skipped = (volume as *const i32).add(3).read_unaligned();
        let list = (volume as *const [f32; 4]).add(1);
        let out = out as *mut i32;
        let mut visible = 0usize;
        for i in 0..count as usize {
            let state = filled.add(i).read();
            if state == 0 || state & skipped != 0 {
                continue;
            }
            let o = origins.add(i).read();
            let mut min = [0f32; 3];
            let mut nearest = 0f32;
            for a in 0..3 {
                min[a] = (o[a] as f64 - c[a]) as f32;
                // Distanza dal cubo lungo quest'asse: 0 se ci si e' dentro
                let low = min[a];
                let high = -(min[a] + 16.0);
                let d = if low > high { low } else { high };
                nearest = if d > nearest { d } else { nearest };
            }
            if nearest > outer {
                continue;
            }
            let mut inside = true;
            if !(nearest <= inner) {
                for p in 0..planes as usize {
                    let [x, y, z, w] = list.add(p).read_unaligned();
                    let px = if x < 0.0 { min[0] } else { min[0] + 16.0 };
                    let py = if y < 0.0 { min[1] } else { min[1] + 16.0 };
                    let pz = if z < 0.0 { min[2] } else { min[2] + 16.0 };
                    inside &= x * px + y * py + z * pz >= -w;
                }
            }
            out.add(visible).write(i as i32);
            visible += inside as usize;
        }
        visible as i32
    }
}

/// Dissolvenza fra due fotogrammi di una texture animata (acqua, lava, prismarino): a * amount + b * (1 - amount) per
/// ogni colore, trasparenza del primo. Gli stessi conti e gli stessi arrotondamenti di Minecraft.
#[no_mangle]
pub unsafe extern "system" fn Java_dev_magnesium_natives_Natives_mixFrames(
    _env: Env, _class: Class, a: i64, b: i64, stride: i32, width: i32, height: i32, amount: f64, out: i64,
) {
    unsafe {
        let (a, b, out) = (a as *const u32, b as *const u32, out as *mut u32);
        let rest = 1.0 - amount;
        for y in 0..height as usize {
            let (a, b, out) = (a.add(y * stride as usize), b.add(y * stride as usize), out.add(y * width as usize));
            for x in 0..width as usize {
                let (p, q) = (a.add(x).read_unaligned(), b.add(x).read_unaligned());
                let mix = |shift: u32| -> u32 {
                    let value = amount * (p >> shift & 255) as i32 as f64 + rest * (q >> shift & 255) as i32 as f64;
                    (value.to_int_unchecked::<i32>() as u32) << shift
                };
                out.add(x).write_unaligned(p & 0xFF00_0000 | mix(16) | mix(8) | mix(0));
            }
        }
    }
}
