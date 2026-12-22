//! Un chunk di terreno lontano dal generatore del mondo: Java misura il rumore solo agli angoli delle celle da 4
//! blocchi, come fa il gioco, e qui si ricavano tutte le colonne in mezzo, l'acqua, le pareti e gli alberi.

use crate::{Class, Env};

/// Per ogni quadrato di 4 x 4 blocchi, 8 parole: cima, lato, acqua, chioma, lato della chioma, pietra (colori),
/// alberi (f32, quanta superficie coprono), tipo di albero.
const QUART: usize = 8;
/// I dati arrivano con un quadrato in piu' da ogni parte, cosi' le chiome passano da un chunk all'altro.
const QUARTS: usize = 6;
/// Lato del riquadro in cui cresce al massimo un albero.
const PLOT: i32 = 6;

#[inline(always)]
fn hash(x: i32, z: i32) -> u32 {
    let mut h = (x as u32).wrapping_mul(0x9E37_79B1) ^ (z as u32).wrapping_mul(0x85EB_CA77);
    h ^= h >> 15;
    h = h.wrapping_mul(0xC2B2_AE3D);
    h ^= h >> 13;
    h = h.wrapping_mul(0x27D4_EB2F);
    h ^ h >> 16
}

/// Quanto e' alta la chioma a `d` blocchi dal tronco; 0 se non ci arriva. `h`: numero casuale dell'albero.
#[inline(always)]
fn crown(kind: i32, h: u32, dx: i32, dz: i32) -> i32 {
    let (dx, dz) = (dx.abs(), dz.abs());
    let far = dx.max(dz);
    let near = dx + dz;
    let tall = (h >> 24 & 3) as i32;
    match kind {
        // Abete: un cono
        1 => {
            let top = 8 + tall;
            match (far, near) {
                (0, _) => top,
                (_, 1) => top - 2,
                (1, _) => top - 4,
                (2, 2..=3) => top - 5,
                _ => 0,
            }
        }
        // Quercia scura e mangrovia: larghe e piatte
        2 => {
            let top = 6 + (tall >> 1);
            match far {
                0..=1 => top,
                2 => top - (near == 4) as i32,
                3 if near <= 4 => top - 2,
                _ => 0,
            }
        }
        // Giungla: alte
        3 => {
            let top = 8 + tall * 2;
            match far {
                0..=1 => top,
                2 if near <= 3 => top - 2,
                _ => 0,
            }
        }
        // Acacia: un ombrello
        4 => {
            let top = 6 + (tall >> 1);
            match far {
                0..=1 => top,
                2 => top - 1,
                3 if near <= 4 => top - 1,
                _ => 0,
            }
        }
        // Quercia e betulla
        _ => {
            let top = 5 + (tall >> 1);
            match (far, near) {
                (0, _) | (_, 1) => top,
                (1, _) => top - 1,
                (2, 2..=3) => top - 2,
                _ => 0,
            }
        }
    }
}

/// Un colore un poco piu' chiaro o piu' scuro. `amount` in 256-esimi.
#[inline(always)]
fn shade(color: u32, amount: u32) -> u32 {
    let mut out = 0xFF00_0000;
    let mut shift = 0;
    while shift < 24 {
        out |= ((color >> shift & 255) * amount >> 8).min(255) << shift;
        shift += 8;
    }
    out
}

struct Land {
    corners: *const f32,
    quarts: *const u32,
    base_x: i32,
    base_z: i32,
    sea: i32,
}

impl Land {
    /// Altezza del suolo, fra i quattro angoli. `x` e `z` da -4 a 19.
    #[inline(always)]
    unsafe fn ground(&self, x: i32, z: i32) -> i32 {
        unsafe {
            let (cx, cz) = ((x + 4) >> 2, (z + 4) >> 2);
            let (fx, fz) = ((x & 3) as f32 * 0.25, (z & 3) as f32 * 0.25);
            let at = |i: i32, j: i32| self.corners.add((j * (QUARTS as i32 + 1) + i) as usize).read_unaligned();
            let (a, b) = (at(cx, cz), at(cx + 1, cz));
            let (c, d) = (at(cx, cz + 1), at(cx + 1, cz + 1));
            let near = a + (b - a) * fx;
            let far = c + (d - c) * fx;
            let h = near + (far - near) * fz;
            // Per eccesso: il blocco e' pieno se il rumore al suo piano e' positivo
            let whole = h as i32;
            whole + (h > whole as f32) as i32
        }
    }

    #[inline(always)]
    fn quart(&self, x: i32, z: i32) -> *const u32 {
        let (qx, qz) = ((x + 4) >> 2, (z + 4) >> 2);
        unsafe { self.quarts.add((qz as usize * QUARTS + qx as usize) * QUART) }
    }

    /// L'albero piu' alto sopra questa colonna: altezza della cima e indice del suo quadrato. 0 se non ce n'e'.
    #[inline(always)]
    unsafe fn tree(&self, x: i32, z: i32) -> (i32, *const u32, u32) {
        unsafe {
            let (wx, wz) = (self.base_x + x, self.base_z + z);
            let (plot_x, plot_z) = (wx.div_euclid(PLOT), wz.div_euclid(PLOT));
            let mut best = (0, self.quarts, 0);
            for pz in plot_z - 1..=plot_z + 1 {
                for px in plot_x - 1..=plot_x + 1 {
                    let h = hash(px, pz);
                    let (tx, tz) = (px * PLOT + 1 + (h & 3) as i32, pz * PLOT + 1 + (h >> 2 & 3) as i32);
                    let (dx, dz) = (wx - tx, wz - tz);
                    if dx.abs() > 3 || dz.abs() > 3 {
                        continue;
                    }
                    // Le radici possono stare fuori dai dati: allora vale il quadrato piu' vicino
                    let (lx, lz) = ((tx - self.base_x).max(-4).min(19), (tz - self.base_z).max(-4).min(19));
                    let quart = self.quart(lx, lz);
                    let density = f32::from_bits(quart.add(6).read_unaligned());
                    if (h >> 8 & 255) as f32 >= density * 256.0 {
                        continue;
                    }
                    let root = self.ground(lx, lz);
                    if root <= self.sea {
                        continue;
                    }
                    let crown = crown(quart.add(7).read_unaligned() as i32, h, dx, dz);
                    if crown > 0 && root + crown > best.0 {
                        best = (root + crown, quart, h);
                    }
                }
            }
            best
        }
    }
}

/// # Safety
/// `corners`: 7 x 7 altezze f32, da -4 a 20 blocchi. `quarts`: 6 x 6 quadrati da 8 parole. `out`: per ognuna delle
/// (16 / step)^2 colonne altezza i32, colore, colore dei lati. `step` 1, 2 o 4.
#[no_mangle]
pub unsafe extern "system" fn Java_dev_magnesium_natives_Natives_farChunk(
    _env: Env, _class: Class, corners: i64, quarts: i64, base_x: i32, base_z: i32, step: i32, sea: i32, out: i64,
) {
    unsafe {
        let land = Land { corners: corners as *const f32, quarts: quarts as *const u32, base_x, base_z, sea };
        let mut out = out as *mut u32;
        let mut z = step >> 1;
        while z < 16 {
            let mut x = step >> 1;
            while x < 16 {
                let ground = land.ground(x, z);
                let quart = land.quart(x, z);
                let (mut height, mut top, mut side);
                if ground <= sea {
                    height = sea;
                    top = quart.add(2).read_unaligned();
                    side = top;
                } else {
                    height = ground;
                    top = quart.read_unaligned();
                    side = quart.add(1).read_unaligned();
                    // Sotto l'erba c'e' poca terra: le pareti alte sono di pietra
                    let lowest = land.ground(x - 1, z).min(land.ground(x + 1, z)).min(land.ground(x, z - 1)).min(land.ground(x, z + 1));
                    if ground - lowest > 4 {
                        side = quart.add(5).read_unaligned();
                    }
                }
                let (tree, wood, h) = land.tree(x, z);
                if tree > height {
                    height = tree;
                    // Ogni albero ha un verde un poco suo
                    let amount = 236 + (h >> 16 & 31);
                    top = shade(wood.add(3).read_unaligned(), amount);
                    side = shade(wood.add(4).read_unaligned(), amount);
                }
                out.write_unaligned(height as u32);
                out.add(1).write_unaligned(top);
                out.add(2).write_unaligned(side);
                out = out.add(3);
                x += step;
            }
            z += step;
        }
    }
}
