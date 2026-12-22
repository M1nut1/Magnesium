//! Parte nativa di Magnesium: solo calcoli su memoria gia' allocata da Java.
//! Niente libreria standard, niente allocazioni, niente dipendenze dal sistema operativo:
//! la stessa sorgente vale per Windows, macOS e Linux.
//!
//! Ogni formula ripete quella di Java nello stesso ordine: i risultati sono identici bit per bit.
#![no_std]

use core::ffi::c_void;

mod draws;
mod lod;
mod noise;

type Env = *mut c_void;
type Class = *mut c_void;

/// Cambia a ogni modifica delle funzioni: Java rifiuta una libreria di un'altra versione.
#[no_mangle]
pub extern "system" fn Java_dev_magnesium_natives_Natives_version(_env: Env, _class: Class) -> i32 {
    11
}

#[inline(always)]
unsafe fn read(base: *const f32, i: usize) -> f32 {
    unsafe { base.add(i).read_unaligned() }
}

/// Come BufferVertexConsumer.normalIntValue
#[inline(always)]
fn pack_normal(value: f32) -> u32 {
    // Mth.clamp(v, -1, 1): con NaN Java restituisce NaN, che diventa 0
    let clamped = if value < -1.0 { -1.0 } else if value > 1.0 { 1.0 } else { value };
    ((clamped * 127.0) as i32 as u32) & 255
}

/// Cubo: corner_count, face_count (i32), poi 8 angoli * 3 f32, 6 normali * 3 f32, 24 vertici * (angolo i32, u f32, v f32).
/// Trasformazione: matrice 4x4 e poi 3x3, per colonne come in JOML.
/// Scrive vertici da 36 byte: posizione, colore, uv, overlay, luce, normale.
///
/// # Safety
/// Gli indirizzi arrivano da Java, che garantisce spazio per 24 vertici in `out`.
#[no_mangle]
pub unsafe extern "system" fn Java_dev_magnesium_natives_Natives_writeCube(
    _env: Env, _class: Class, cube: i64, transform: i64, out: i64, color: i32, overlay: i32, light: i32,
) {
    unsafe {
        let header = cube as *const i32;
        let corner_count = (header.read_unaligned() as usize).min(8);
        let face_count = (header.add(1).read_unaligned() as usize).min(6);
        let corners = (cube as *const f32).add(2);
        let normals = corners.add(24);
        let vertices = normals.add(18);
        let m = transform as *const f32;
        let n = m.add(16);

        let mut positions = [[0f32; 3]; 8];
        for i in 0..corner_count {
            let (x, y, z) = (read(corners, i * 3), read(corners, i * 3 + 1), read(corners, i * 3 + 2));
            for r in 0..3 {
                positions[i][r] = read(m, r) * x + (read(m, 4 + r) * y + (read(m, 8 + r) * z + read(m, 12 + r)));
            }
        }

        let mut o = out as *mut u8;
        for face in 0..face_count {
            let (x, y, z) = (read(normals, face * 3), read(normals, face * 3 + 1), read(normals, face * 3 + 2));
            let mut packed = 0u32;
            for r in 0..3 {
                packed |= pack_normal(read(n, r) * x + (read(n, 3 + r) * y + read(n, 6 + r) * z)) << (r * 8);
            }
            for i in 0..4 {
                let v = vertices.add((face * 4 + i) * 3);
                let p = &positions[(v as *const i32).read_unaligned() as usize & 7];
                let f = o as *mut f32;
                let w = o as *mut u32;
                f.write_unaligned(p[0]);
                f.add(1).write_unaligned(p[1]);
                f.add(2).write_unaligned(p[2]);
                w.add(3).write_unaligned(color as u32);
                f.add(4).write_unaligned(read(v, 1));
                f.add(5).write_unaligned(read(v, 2));
                w.add(6).write_unaligned(overlay as u32);
                w.add(7).write_unaligned(light as u32);
                // Il byte 35 e' riempimento: nessuno lo legge
                w.add(8).write_unaligned(packed);
                o = o.add(36);
            }
        }
    }
}

/// Sposta i vertici del terreno (`stride` byte l'uno) nelle coordinate della regione.
///
/// # Safety
/// `vertices` deve puntare a `count` vertici.
#[no_mangle]
pub unsafe extern "system" fn Java_dev_magnesium_natives_Natives_translate(
    _env: Env, _class: Class, vertices: i64, count: i32, x: f32, y: f32, z: f32, stride: i32,
) {
    unsafe {
        let words = (stride / 4) as usize;
        let mut p = vertices as *mut f32;
        for _ in 0..count {
            p.write_unaligned(p.read_unaligned() + x);
            p.add(1).write_unaligned(p.add(1).read_unaligned() + y);
            p.add(2).write_unaligned(p.add(2).read_unaligned() + z);
            p = p.add(words);
        }
    }
}

/// Gruppi di facce, nell'ordine in cui finiscono in memoria: quelle che di solito si vedono insieme stanno vicine.
/// 0 giu', 1 ovest, 2 nord, 3 su, 4 storte, 5 sud, 6 est.
const CROOKED: usize = 4;

/// Come `translate`, ma copia in `out` i quad raggruppati per la direzione in cui guardano, senza cambiare
/// l'ordine dentro ogni gruppo. `info`: 7 i32 (quad per gruppo) e 7 f32 (il piano piu' favorevole di ogni
/// gruppo: oltre quello, da dietro, nessuna delle sue facce si puo' vedere), e 1 i32: 0 se nessun vertice
/// riceve luce dal cielo.
///
/// # Safety
/// `vertices` contiene `count` vertici da `stride` byte (32, o 52 con gli shader), `out` spazio per altrettanti
/// piu' un byte per quad.
#[no_mangle]
pub unsafe extern "system" fn Java_dev_magnesium_natives_Natives_sortFaces(
    _env: Env, _class: Class, vertices: i64, count: i32, x: f32, y: f32, z: f32, out: i64, info: i64, stride: i32,
) {
    unsafe {
        if stride == 52 {
            sort_faces::<13>(vertices, count, x, y, z, out, info);
        } else {
            sort_faces::<8>(vertices, count, x, y, z, out, info);
        }
    }
}

/// `W`: parole da 32 bit per vertice, fisse per ogni versione cosi' le copie restano poche istruzioni.
unsafe fn sort_faces<const W: usize>(vertices: i64, count: i32, x: f32, y: f32, z: f32, out: i64, info: i64) {
    unsafe {
        let stride = W * 4;
        let quads = (count / 4) as usize;
        let source = vertices as *const u8;
        let out = out as *mut u8;
        let groups = out.add(quads * stride * 4);
        let move_by = [x, y, z];
        // Lunghi 8 e non 7: con `& 7` il compilatore sa che non si esce mai
        let mut counts = [0usize; 8];
        let mut planes = [f32::MIN, f32::MIN, f32::MIN, f32::MAX, 0.0, f32::MAX, f32::MAX, 0.0];
        let mut sky = 0u16;
        for q in 0..quads {
            let mut v = [[0f32; 3]; 4];
            for (i, corner) in v.iter_mut().enumerate() {
                let vertex = source.add((q * 4 + i) * stride);
                *corner = (vertex as *const [f32; 3]).read_unaligned();
                sky |= (vertex.add(26) as *const u16).read_unaligned();
            }
            let mut group = CROOKED;
            for axis in 0..3 {
                let plane = v[0][axis];
                if v[1][axis] != plane || v[2][axis] != plane || v[3][axis] != plane {
                    continue;
                }
                let (a, b) = ((axis + 1) % 3, (axis + 2) % 3);
                // I due triangoli come li vede la scheda video: 0 1 2 e 2 3 0
                let side = |i: usize, j: usize, k: usize| {
                    (v[j][a] - v[i][a]) * (v[k][b] - v[i][b]) - (v[j][b] - v[i][b]) * (v[k][a] - v[i][a])
                };
                let (first, second) = (side(0, 1, 2), side(2, 3, 0));
                let positive = first > 0.0 && second > 0.0;
                if positive || first < 0.0 && second < 0.0 {
                    group = match (axis, positive) {
                        (0, false) => 1,
                        (0, true) => 6,
                        (1, false) => 0,
                        (1, true) => 3,
                        (_, false) => 2,
                        (_, true) => 5,
                    };
                    let at = plane + move_by[axis];
                    if positive == (at < planes[group]) {
                        planes[group] = at;
                    }
                }
                break;
            }
            groups.add(q).write(group as u8);
            counts[group] += 1;
        }
        let mut next = [0usize; 8];
        for g in 1..7 {
            next[g] = next[g - 1] + counts[g - 1];
        }
        for q in 0..quads {
            let group = groups.add(q).read() as usize & 7;
            let from = source.add(q * 4 * stride);
            let to = out.add(next[group] * 4 * stride);
            next[group] += 1;
            for i in 0..4 {
                let source = from.add(i * stride) as *const u32;
                let target = to.add(i * stride) as *mut u32;
                let moved = [(source as *const f32).read_unaligned() + x, (source.add(1) as *const f32).read_unaligned() + y, (source.add(2) as *const f32).read_unaligned() + z];
                (target as *mut [f32; 3]).write_unaligned(moved);
                // Il resto sono bit da copiare cosi' come sono
                for w in 3..W {
                    target.add(w).write_unaligned(source.add(w).read_unaligned());
                }
            }
        }
        let info = info as *mut i32;
        for g in 0..7 {
            info.add(g).write_unaligned(counts[g] as i32);
            (info as *mut f32).add(7 + g).write_unaligned(planes[g]);
        }
        info.add(14).write_unaligned(sky as i32);
    }
}

#[inline(always)]
fn first_active(active: &[u64; 4]) -> Option<usize> {
    let mut i = 0;
    while i < 4 {
        if active[i] != 0 {
            return Some(i);
        }
        i += 1;
    }
    None
}

/// Riempimento delle cavita' di una sezione 16x16x16, 16 blocchi alla volta.
/// `blocks`: 64 parole da 64 bit, bit x | z << 4 | y << 8, 1 = opaco. Viene modificato.
/// `faces`: riceve, per ogni cavita' che tocca il bordo, le facce che collega (bit nell'ordine di Direction).
/// Restituisce quante sono.
///
/// # Safety
/// `blocks` deve avere 512 byte, `faces` spazio per 1352 byte.
#[no_mangle]
pub unsafe extern "system" fn Java_dev_magnesium_natives_Natives_connectFaces(_env: Env, _class: Class, blocks: i64, faces: i64) -> i32 {
    unsafe {
        // Una riga = 16 blocchi lungo x. Riga r = z | y << 4
        let rows = blocks as *mut u16;
        let out = faces as *mut u8;
        let mut found = 0usize;
        // Blocchi da cui ripartire, per riga, e quali righe ne hanno: cosi' non serve una pila che puo' riempirsi
        let mut pending = core::mem::MaybeUninit::<[u16; 256]>::uninit();
        // Azzerato a mano: un ciclo normale diventerebbe una chiamata a memset, che senza libreria C non esiste
        for i in 0..64 {
            (pending.as_mut_ptr() as *mut u64).add(i).write_volatile(0);
        }
        let pending = &mut *pending.as_mut_ptr();
        let mut active = [0u64; 4];

        for r in 0..256usize {
            let (z, y) = (r & 15, r >> 4);
            let edge: u16 = if z == 0 || z == 15 || y == 0 || y == 15 { 0xFFFF } else { 0x8001 };
            loop {
                let free = !*rows.add(r) & edge;
                if free == 0 {
                    break;
                }
                let mut mask = 0u8;
                pending[r] = free & free.wrapping_neg();
                active[r >> 6] |= 1 << (r & 63);
                while let Some(word) = first_active(&active) {
                    let bit = active[word].trailing_zeros() as usize;
                    active[word] &= active[word] - 1;
                    let row = (word << 6 | bit) & 255;
                    let open = !*rows.add(row);
                    let mut run = pending[row] & open;
                    pending[row] = 0;
                    if run == 0 {
                        continue;
                    }
                    // Allarga lungo x finche' c'e' spazio
                    loop {
                        let next = (run | run << 1 | run >> 1) & open;
                        if next == run {
                            break;
                        }
                        run = next;
                    }
                    *rows.add(row) |= run;
                    let (z, y) = (row & 15, row >> 4);
                    if run & 1 != 0 {
                        mask |= 16;
                    }
                    if run & 0x8000 != 0 {
                        mask |= 32;
                    }
                    let mut visit = |neighbour: usize| {
                        let neighbour = neighbour & 255;
                        let seeds = run & !*rows.add(neighbour);
                        if seeds != 0 {
                            pending[neighbour] |= seeds;
                            active[neighbour >> 6] |= 1 << (neighbour & 63);
                        }
                    };
                    if y == 0 { mask |= 1 } else { visit(row.wrapping_sub(16)) }
                    if y == 15 { mask |= 2 } else { visit(row + 16) }
                    if z == 0 { mask |= 4 } else { visit(row.wrapping_sub(1)) }
                    if z == 15 { mask |= 8 } else { visit(row + 1) }
                }
                out.add(found).write(mask);
                found += 1;
            }
        }
        found as i32
    }
}

/// Quali sezioni 16x16x16 sono dentro la visuale. Stessi conti di FrustumIntersection.testAab di JOML.
/// `origins`: gruppi di 8 sezioni, ognuno 8 x, 8 y, 8 z in f64, cosi' il processore ne controlla piu' insieme.
/// `frustum`: 3 f64 (telecamera) e poi 6 piani * 4 f32.
/// Scrive in `out` gli indici di quelle visibili, in ordine, e restituisce quante sono.
///
/// # Safety
/// `origins` contiene `count` sezioni arrotondate al gruppo intero, `out` spazio per `count` + 8 i32.
#[no_mangle]
pub unsafe extern "system" fn Java_dev_magnesium_natives_Natives_cullSections(
    _env: Env, _class: Class, origins: i64, count: i32, frustum: i64, out: i64,
) -> i32 {
    unsafe {
        let origins = origins as *const [f64; 8];
        let camera = frustum as *const f64;
        let planes = camera.add(3) as *const [f32; 4];
        let out = out as *mut i32;
        let count = count as usize;
        let mut visible = 0usize;
        let mut group = 0usize;
        while group * 8 < count {
            // corner[asse][0] = minimo, corner[asse][1] = massimo
            let mut corner = [[[0f32; 8]; 2]; 3];
            for axis in 0..3 {
                let from = origins.add(group * 3 + axis).read_unaligned();
                let c = camera.add(axis).read_unaligned();
                for i in 0..8 {
                    corner[axis][0][i] = (from[i] - c) as f32;
                    corner[axis][1][i] = (from[i] + 16.0 - c) as f32;
                }
            }
            let mut outside = [0u32; 8];
            for p in 0..6 {
                let [a, b, c, d] = planes.add(p).read_unaligned();
                let x = &corner[0][(a >= 0.0) as usize];
                let y = &corner[1][(b >= 0.0) as usize];
                let z = &corner[2][(c >= 0.0) as usize];
                for i in 0..8 {
                    outside[i] |= !(a * x[i] + b * y[i] + c * z[i] >= -d) as u32;
                }
            }
            for i in 0..8 {
                out.add(visible).write_unaligned((group * 8 + i) as i32);
                visible += (outside[i] == 0 && group * 8 + i < count) as usize;
            }
            group += 1;
        }
        visible as i32
    }
}

const UNKNOWN: i32 = i32::MIN;

#[inline(always)]
/// Di quanto sporgono i bordi per non lasciare fessure: almeno un passo del formato compatto.
#[inline(always)]
fn edge(size: f32) -> f32 {
    let e = size / 128.0;
    if e < 1.0 / 64.0 { 1.0 / 64.0 } else { e }
}

/// Senza shader bastano 12 byte per vertice: posizione in passi di 1/scale (1/16 in altezza, da -1024) e colore.
/// La luce e' uguale per tutti.
unsafe fn pack_plain(source: *const u8, count: usize, out: *mut u8, scale: f32) {
    unsafe {
        let pack = |value: f32| -> u32 {
            let v = (value + 0.5) as i32;
            if v < 0 { 0 } else if v > 65535 { 65535 } else { v as u32 }
        };
        for v in 0..count {
            let p = source.add(v * 32) as *const f32;
            let x = pack(p.read_unaligned() * scale + 16.0);
            let y = pack((p.add(1).read_unaligned() + 1024.0) * 16.0);
            let z = pack(p.add(2).read_unaligned() * scale + 16.0);
            let o = out.add(v * 12) as *mut u32;
            o.write_unaligned(x | y << 16);
            o.add(1).write_unaligned(z);
            o.add(2).write_unaligned((p.add(3) as *const u32).read_unaligned());
        }
    }
}

unsafe fn lod_quad(out: *mut u8, corners: [[f32; 3]; 4], color: u32, shade: u32, normal: u32) {
    unsafe {
        let r = (color & 255) * shade / 255;
        let g = (color >> 8 & 255) * shade / 255;
        let b = (color >> 16 & 255) * shade / 255;
        let tint = r | g << 8 | b << 16 | 0xFF00_0000;
        let mut o = out;
        for c in corners {
            let f = o as *mut f32;
            let w = o as *mut u32;
            f.write_unaligned(c[0]);
            f.add(1).write_unaligned(c[1]);
            f.add(2).write_unaligned(c[2]);
            w.add(3).write_unaligned(tint);
            f.add(4).write_unaligned(0.5);
            f.add(5).write_unaligned(0.5);
            // Luce del cielo piena, nessuna luce dei blocchi
            w.add(6).write_unaligned(240 << 16);
            w.add(7).write_unaligned(normal);
            o = o.add(32);
        }
    }
}

/// Geometria di una casella di terreno lontano: colonne a blocchi, viste da fuori. `n` arriva al massimo a 128.
/// `grid`: (n+2)^2 altezze i32 (i32::MIN = niente), poi altrettanti colori RGBA, con un bordo di vicini.
/// Con `flags` & 1 segue un terzo piano: il colore dei lati di ogni colonna, usato per le pareti.
/// Scrive vertici nel formato BLOCK da 32 byte e ne restituisce il numero.
///
/// # Safety
/// `out` deve avere spazio per n*n*20 vertici.
#[no_mangle]
pub unsafe extern "system" fn Java_dev_magnesium_natives_Natives_buildFarTile(
    _env: Env, _class: Class, grid: i64, n: i32, cell: i32, out: i64, flags: i32,
) -> i32 {
    unsafe {
        let n = n as usize;
        let w = n + 2;
        let heights = grid as *const i32;
        let colors = heights.add(w * w) as *const u32;
        let start = out as *mut u8;
        let mut quads = 0usize;
        let at = |x: usize, z: usize| heights.add(z * w + x).read_unaligned();
        let size = cell as f32;

        let color_at = |x: usize, z: usize| colors.add(z * w + x).read_unaligned();
        let sides = if flags & 1 != 0 { colors.add(w * w) } else { colors };
        let side_at = |x: usize, z: usize| sides.add(z * w + x).read_unaligned();
        // Coperchi: celle uguali vicine (mare, pianure) diventano un solo rettangolo
        // Un bit per cella gia' coperta, due parole per riga. Scritto cosi' perche' non diventi una chiamata a memset,
        // che su Windows qui non c'e'
        let mut memory = core::mem::MaybeUninit::<[u64; 2 * 129]>::uninit();
        let done = memory.as_mut_ptr() as *mut u64;
        for z in 0..2 * (n + 1) {
            done.add(z).write_volatile(0);
        }
        let taken = |x: usize, z: usize| *done.add(z * 2 + ((x - 1) >> 6)) >> ((x - 1) & 63) & 1 != 0;
        for z in 1..=n {
            let mut x = 1;
            while x <= n {
                let h = at(x, z);
                if h == UNKNOWN || taken(x, z) {
                    x += 1;
                    continue;
                }
                let color = color_at(x, z);
                let free = |x: usize, z: usize| {
                    !taken(x, z) && at(x, z) == h && color_at(x, z) == color
                };
                let mut end = x + 1;
                while end <= n && free(end, z) {
                    end += 1;
                }
                let mut last = z + 1;
                'rows: while last <= n {
                    for c in x..end {
                        if !free(c, last) {
                            break 'rows;
                        }
                    }
                    last += 1;
                }
                for row in z..last {
                    for c in x..end {
                        *done.add(row * 2 + ((c - 1) >> 6)) |= 1u64 << ((c - 1) & 63);
                    }
                }
                let (x0, x1) = ((x - 1) as f32 * size, (end - 1) as f32 * size);
                let (z0, z1) = ((z - 1) as f32 * size, (last - 1) as f32 * size);
                let top = h as f32;
                // Un pelo piu' largo: fra rettangoli di misura diversa resterebbero fessure da cui si vede il cielo
                let e = edge(size);
                let (x0, x1, z0, z1) = (x0 - e, x1 + e, z0 - e, z1 + e);
                lod_quad(start.add(quads * 128), [[x0, top, z0], [x0, top, z1], [x1, top, z1], [x1, top, z0]], color, 255, 0x7F00);
                quads += 1;
                x = end;
            }
        }
        // Pareti: per ogni lato, i tratti di fila con la stessa cima, lo stesso fondo e lo stesso colore
        for side in 0..4usize {
            for line in 1..=n {
                let cell_at = |i: usize| if side < 2 { (i, line) } else { (line, i) };
                let bottom_at = |i: usize| {
                    let (x, z) = cell_at(i);
                    let h = at(x, z);
                    if h == UNKNOWN {
                        return h;
                    }
                    let (nx, nz, border) = match side {
                        0 => (x, z - 1, z == 1),
                        1 => (x, z + 1, z == n),
                        2 => (x - 1, z, x == 1),
                        _ => (x + 1, z, x == n),
                    };
                    let other = at(nx, nz);
                    // Ai bordi la casella vicina puo' avere un altro dettaglio: si scende un po' di piu'
                    if other == UNKNOWN { h - 24 } else if border { other.min(h) - cell } else { other }
                };
                let mut i = 1;
                while i <= n {
                    let (x, z) = cell_at(i);
                    let (h, bottom) = (at(x, z), bottom_at(i));
                    if h == UNKNOWN || bottom >= h {
                        i += 1;
                        continue;
                    }
                    let color = side_at(x, z);
                    // Una parete sola anche se il fondo cambia: si scende fino al piu' basso, e quello che avanza resta
                    // sotto il terreno accanto, dove nessuno lo vede. Vale anche dove il vicino e' piu' alto.
                    let mut bottom = bottom;
                    let mut end = i + 1;
                    let mut next = end;
                    while next <= n {
                        let (x, z) = cell_at(next);
                        if at(x, z) != h || side_at(x, z) != color {
                            break;
                        }
                        let other = bottom_at(next);
                        next += 1;
                        if other < h {
                            bottom = bottom.min(other);
                            end = next;
                        }
                    }
                    let (a, b) = ((i - 1) as f32 * size - edge(size), (end - 1) as f32 * size + edge(size));
                    let (near, far) = ((line - 1) as f32 * size, line as f32 * size);
                    let (low, top) = (bottom as f32, h as f32);
                    let (corners, shade, normal) = match side {
                        0 => ([[b, top, near], [b, low, near], [a, low, near], [a, top, near]], 204, 0x81_0000),
                        1 => ([[a, top, far], [a, low, far], [b, low, far], [b, top, far]], 204, 0x7F_0000),
                        2 => ([[near, top, a], [near, low, a], [near, low, b], [near, top, b]], 153, 0x81),
                        _ => ([[far, top, b], [far, low, b], [far, low, a], [far, top, a]], 153, 0x7F),
                    };
                    lod_quad(start.add(quads * 128), corners, color, shade, normal);
                    quads += 1;
                    i = end;
                }
            }
        }
        (quads * 4) as i32
    }
}

/// Windows lo pretende in ogni libreria che usa numeri con la virgola.
#[cfg(target_os = "windows")]
#[no_mangle]
pub static _fltused: i32 = 0;

#[cfg(not(test))]
#[panic_handler]
fn panic(_info: &core::panic::PanicInfo) -> ! {
    loop {}
}

/// Vertici del terreno lontano (formato BLOCK da 32 byte, come li scrive `buildFarTile`) nel formato che gli
/// shader si aspettano da Distant Horizons: 16 byte, posizione in u16 (y + 1024), luce e piccolo scarto in un u16,
/// colore senza l'ombreggiatura fissa, poi materiale e direzione.
///
/// # Safety
/// `out` deve avere spazio per `count` * 16 byte.
#[no_mangle]
pub unsafe extern "system" fn Java_dev_magnesium_natives_Natives_lodVertices(_env: Env, _class: Class, vertices: i64, count: i32, out: i64, scale: f32) {
    unsafe {
        if scale != 0.0 {
            pack_plain(vertices as *const u8, count as usize, out as *mut u8, scale);
            return;
        }
        let source = vertices as *const u8;
        let out = out as *mut u8;
        for v in 0..count as usize {
            let s = source.add(v * 32);
            let p = s as *const f32;
            let (x, y, z) = (p.read_unaligned(), p.add(1).read_unaligned(), p.add(2).read_unaligned());
            let color = (s.add(12) as *const u32).read_unaligned();
            let light = (s.add(24) as *const u32).read_unaligned();
            let normal = (s.add(28) as *const u32).read_unaligned();
            let (nx, ny, nz) = (normal as u8 as i8, (normal >> 8) as u8 as i8, (normal >> 16) as u8 as i8);
            // Indici di Iris: giu', su, nord, sud, ovest, est
            let (face, shade) = if ny > 64 {
                (1u32, 255u32)
            } else if ny < -64 {
                (0, 255)
            } else if nz < -64 {
                (2, 204)
            } else if nz > 64 {
                (3, 204)
            } else if nx < -64 {
                (4, 153)
            } else {
                (5, 153)
            };
            let unshade = |c: u32| -> u32 {
                let value = (c * 255 + shade / 2) / shade;
                if value > 255 { 255 } else { value }
            };
            let (r, g, b) = (unshade(color & 255), unshade(color >> 8 & 255), unshade(color >> 16 & 255));
            // Le pareti sporgono di poco per non lasciare fessure: lo dice lo scarto, la posizione resta intera
            let mut micro = 0u32;
            let round = |value: f32, shift: u32, micro: &mut u32| -> u32 {
                let whole = if value >= 0.0 { (value + 0.5) as i32 } else { (value - 0.5) as i32 };
                let rest = value - whole as f32;
                if rest > 0.001 {
                    *micro |= 1 << shift;
                } else if rest < -0.001 {
                    *micro |= 3 << shift;
                }
                whole as u32 & 0xFFFF
            };
            let ux = round(x, 0, &mut micro);
            let uy = round(y + 1024.0, 2, &mut micro);
            let uz = round(z, 4, &mut micro);
            micro &= !(3 << 2);
            let block = (light & 0xFFFF) >> 4 & 15;
            let sky = (light >> 16) >> 4 & 15;
            let lights = block << 4 | sky;
            // Materiale come in Distant Horizons: 12 acqua, 13 erba, 9 sabbia, 2 pietra
            let material = if face != 1 {
                2u32
            } else if b > r + 24 && b > g {
                12
            } else if g > r + 8 && g > b {
                13
            } else if r > 160 && g > 140 && b < 150 {
                9
            } else {
                2
            };
            let o = out.add(v * 16);
            (o as *mut u32).write_unaligned(ux | uy << 16);
            (o.add(4) as *mut u32).write_unaligned(uz | (lights | micro << 8) << 16);
            (o.add(8) as *mut u32).write_unaligned(r | g << 8 | b << 16 | 0xFF00_0000);
            (o.add(12) as *mut u32).write_unaligned(material | face << 8);
        }
    }
}
