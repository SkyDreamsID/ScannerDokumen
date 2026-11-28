//! Operasi geometri 2D yang dipakai pipeline scanner.

#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub struct Point {
    pub x: f32,
    pub y: f32,
}

/// Empat sudut dokumen, urut: kiri-atas, kanan-atas, kanan-bawah, kiri-bawah.
#[derive(Clone, Copy, Debug)]
pub struct Quad {
    pub pts: [Point; 4],
}

impl Quad {
    /// Fallback bila deteksi gagal: hampir seluruh gambar.
    pub fn full() -> Self {
        let m = 0.01f32;
        Self {
            pts: [
                Point { x: m, y: m },
                Point { x: 1.0 - m, y: m },
                Point { x: 1.0 - m, y: 1.0 - m },
                Point { x: m, y: 1.0 - m },
            ],
        }
    }

    pub fn from_normalized(v: &[f32; 8]) -> Self {
        let c = |x: f32| x.clamp(0.0, 1.0);
        Self {
            pts: [
                Point { x: c(v[0]), y: c(v[1]) },
                Point { x: c(v[2]), y: c(v[3]) },
                Point { x: c(v[4]), y: c(v[5]) },
                Point { x: c(v[6]), y: c(v[7]) },
            ],
        }
    }

    pub fn to_normalized(&self) -> [f32; 8] {
        let mut out = [0f32; 8];
        for (i, p) in self.pts.iter().enumerate() {
            out[i * 2] = p.x;
            out[i * 2 + 1] = p.y;
        }
        out
    }

    /// Ubah koordinat normal (0..1) ke koordinat piksel asli.
    pub fn scaled(&self, w: f32, h: f32) -> [Point; 4] {
        let mut out = [Point::default(); 4];
        for (i, p) in self.pts.iter().enumerate() {
            out[i] = Point { x: p.x * w, y: p.y * h };
        }
        out
    }

    /// Tarik sudut sedikit ke dalam supaya pinggiran kertas tidak ikut ke warp.
    pub fn inset(&self, amount: f32) -> Self {
        let cx = self.pts.iter().map(|p| p.x).sum::<f32>() / 4.0;
        let cy = self.pts.iter().map(|p| p.y).sum::<f32>() / 4.0;
        let mut out = *self;
        for p in &mut out.pts {
            p.x += (cx - p.x) * amount;
            p.y += (cy - p.y) * amount;
        }
        out
    }
}

pub fn distance(a: Point, b: Point) -> f32 {
    ((a.x - b.x).powi(2) + (a.y - b.y).powi(2)).sqrt()
}

/// Luas poligon (mutlak) dengan rumus shoelace.
pub fn polygon_area(pts: &[Point; 4]) -> f32 {
    let mut s = 0f32;
    for i in 0..4 {
        let a = pts[i];
        let b = pts[(i + 1) % 4];
        s += a.x * b.y - b.x * a.y;
    }
    (s / 2.0).abs()
}

/// Sistem linear kecil dengan eliminasi Gauss (pivot sebagian).
pub fn solve_linear(mut a: Vec<Vec<f32>>, mut b: Vec<f32>) -> Option<Vec<f32>> {
    let n = b.len();
    for i in 0..n {
        let mut pivot = i;
        for r in (i + 1)..n {
            if a[r][i].abs() > a[pivot][i].abs() {
                pivot = r;
            }
        }
        if a[pivot][i].abs() < 1e-8 {
            return None;
        }
        a.swap(i, pivot);
        b.swap(i, pivot);

        let d = a[i][i];
        for c in i..n {
            a[i][c] /= d;
        }
        b[i] /= d;

        for r in 0..n {
            if r == i {
                continue;
            }
            let f = a[r][i];
            if f.abs() < 1e-12 {
                continue;
            }
            for c in i..n {
                a[r][c] -= f * a[i][c];
            }
            b[r] -= f * b[i];
        }
    }
    Some(b)
}

/// Cari homografi 3x3 yang memetakan 4 titik `src` ke 4 titik `dst`.
pub fn find_homography(src: &[Point; 4], dst: &[Point; 4]) -> Option<[f32; 9]> {
    let mut a = vec![vec![0f32; 8]; 8];
    let mut b = vec![0f32; 8];

    for i in 0..4 {
        let (x, y) = (src[i].x, src[i].y);
        let (u, v) = (dst[i].x, dst[i].y);
        a[i * 2][0] = x;
        a[i * 2][1] = y;
        a[i * 2][2] = 1.0;
        a[i * 2][6] = -u * x;
        a[i * 2][7] = -u * y;
        b[i * 2] = u;

        a[i * 2 + 1][3] = x;
        a[i * 2 + 1][4] = y;
        a[i * 2 + 1][5] = 1.0;
        a[i * 2 + 1][6] = -v * x;
        a[i * 2 + 1][7] = -v * y;
        b[i * 2 + 1] = v;
    }

    let h = solve_linear(a, b)?;
    Some([
        h[0], h[1], h[2], h[3], h[4], h[5], h[6], h[7], 1.0,
    ])
}

pub fn apply_homography(h: &[f32; 9], p: Point) -> Option<Point> {
    let den = h[6] * p.x + h[7] * p.y + h[8];
    if den.abs() < 1e-8 {
        return None;
    }
    Some(Point {
        x: (h[0] * p.x + h[1] * p.y + h[2]) / den,
        y: (h[3] * p.x + h[4] * p.y + h[5]) / den,
    })
}

/// Irisan garis `x = al*y + bl` dengan garis `y = at*x + bt`.
pub fn intersect_x_of_y(left: (f32, f32), top: (f32, f32)) -> Option<Point> {
    let (al, bl) = left;
    let (at, bt) = top;
    let den = 1.0 - al * at;
    if den.abs() < 1e-6 {
        return None;
    }
    let x = (al * bt + bl) / den;
    Some(Point { x, y: at * x + bt })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn homography_memetakan_keempat_sudut() {
        let src = [
            Point { x: 0.0, y: 0.0 },
            Point { x: 10.0, y: 0.0 },
            Point { x: 10.0, y: 20.0 },
            Point { x: 0.0, y: 20.0 },
        ];
        let dst = [
            Point { x: 1.0, y: 2.0 },
            Point { x: 5.0, y: 1.0 },
            Point { x: 6.0, y: 9.0 },
            Point { x: 0.0, y: 8.0 },
        ];
        let h = find_homography(&src, &dst).expect("homografi harus ada");
        for (a, b) in src.iter().zip(dst.iter()) {
            let got = apply_homography(&h, *a).expect("titik valid");
            assert!((got.x - b.x).abs() < 1e-3, "x: {} vs {}", got.x, b.x);
            assert!((got.y - b.y).abs() < 1e-3, "y: {} vs {}", got.y, b.y);
        }
    }

    #[test]
    fn irisan_garis() {
        let p = intersect_x_of_y((0.0, 2.0), (0.0, 3.0)).expect("berpotongan");
        assert!((p.x - 2.0).abs() < 1e-6);
        assert!((p.y - 3.0).abs() < 1e-6);
    }
}
