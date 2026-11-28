//! Pipeline image processing murni Rust: deteksi tepi, perspective warp, filter.

use crate::geometry::{
    apply_homography, distance, find_homography, intersect_x_of_y, polygon_area, Point, Quad,
};
use image::codecs::jpeg::JpegEncoder;
use image::{
    load_from_memory_with_format, ColorType, GenericImageView, GrayImage, ImageFormat, Luma, Rgb,
    RgbImage,
};

#[derive(Clone)]
struct FloatImage {
    w: u32,
    h: u32,
    data: Vec<f32>,
}

impl FloatImage {
    fn get(&self, x: i32, y: i32) -> f32 {
        if x < 0 || y < 0 || x >= self.w as i32 || y >= self.h as i32 {
            0.0
        } else {
            self.data[(y * self.w as i32 + x) as usize]
        }
    }
}

fn downscale_gray(gray: &GrayImage, max_side: u32) -> (GrayImage, f32) {
    let (w, h) = gray.dimensions();
    let scale = (max_side as f32 / w.max(h) as f32).min(1.0f32);
    if scale >= 0.999 {
        return (gray.clone(), 1.0);
    }
    let nw = ((w as f32 * scale).round() as u32).max(8);
    let nh = ((h as f32 * scale).round() as u32).max(8);
    let out = GrayImage::from_fn(nw, nh, |x, y| {
        let sx0 = (x as f32 / scale).floor() as i32;
        let sx1 = (((x + 1) as f32) / scale).ceil() as i32;
        let sy0 = (y as f32 / scale).floor() as i32;
        let sy1 = (((y + 1) as f32) / scale).ceil() as i32;
        let mut sum = 0u32;
        let mut count = 0u32;
        for yy in sy0..sy1 {
            for xx in sx0..sx1 {
                if xx >= 0 && yy >= 0 && (xx as u32) < w && (yy as u32) < h {
                    sum += gray.get_pixel(xx as u32, yy as u32).0[0] as u32;
                    count += 1;
                }
            }
        }
        Luma([(sum / count.max(1)) as u8])
    });
    let actual = nw as f32 / w as f32;
    (out, actual)
}

fn gaussian_blur(src: &GrayImage, radius: u32) -> GrayImage {
    if radius == 0 {
        return src.clone();
    }
    let sigma = (radius as f32 / 2.0).max(1.0);
    let mut kernel = Vec::with_capacity((radius * 2 + 1) as usize);
    for i in -(radius as i32)..=(radius as i32) {
        kernel.push((-(i * i) as f32 / (2.0 * sigma * sigma)).exp());
    }
    let sum: f32 = kernel.iter().sum();
    for k in &mut kernel {
        *k /= sum;
    }

    let (w, h) = src.dimensions();
    let mut tmp = vec![0f32; (w * h) as usize];
    for y in 0..h {
        for x in 0..w {
            let mut acc = 0f32;
            for (k, kx) in kernel.iter().enumerate() {
                let xx = (x as i32 + k as i32 - radius as i32).clamp(0, w as i32 - 1) as u32;
                acc += src.get_pixel(xx, y).0[0] as f32 * kx;
            }
            tmp[(y * w + x) as usize] = acc;
        }
    }

    let mut out = GrayImage::new(w, h);
    for y in 0..h {
        for x in 0..w {
            let mut acc = 0f32;
            for (k, ky) in kernel.iter().enumerate() {
                let yy = (y as i32 + k as i32 - radius as i32).clamp(0, h as i32 - 1) as u32;
                acc += tmp[(yy * w + x) as usize] * ky;
            }
            out.put_pixel(x, y, Luma([acc.round().clamp(0.0, 255.0) as u8]));
        }
    }
    out
}

fn sobel(gray: &GrayImage) -> FloatImage {
    let (w, h) = gray.dimensions();
    let mut data = vec![0f32; (w * h) as usize];
    for y in 0..h {
        for x in 0..w {
            let at = |dx: i32, dy: i32| -> f32 {
                let xx = (x as i32 + dx).clamp(0, w as i32 - 1) as u32;
                let yy = (y as i32 + dy).clamp(0, h as i32 - 1) as u32;
                gray.get_pixel(xx, yy).0[0] as f32
            };
            let a00 = at(-1, -1);
            let a10 = at(0, -1);
            let a20 = at(1, -1);
            let a01 = at(-1, 0);
            let a21 = at(1, 0);
            let a02 = at(-1, 1);
            let a12 = at(0, 1);
            let a22 = at(1, 1);
            let gx = -a00 + a20 - 2.0 * a01 + 2.0 * a21 - a02 + a22;
            let gy = -a00 - 2.0 * a10 - a20 + a02 + 2.0 * a12 + a22;
            data[(y * w + x) as usize] = (gx * gx + gy * gy).sqrt();
        }
    }
    FloatImage { w, h, data }
}

fn median(values: &mut [f32]) -> f32 {
    if values.is_empty() {
        return 0.0;
    }
    values.sort_by(|a, b| a.partial_cmp(b).unwrap_or(std::cmp::Ordering::Equal));
    let n = values.len();
    if n % 2 == 1 {
        values[n / 2]
    } else {
        (values[n / 2 - 1] + values[n / 2]) / 2.0
    }
}

/// Estimator Theil-Sen: median dari semua kemiringan pasangan titik, lalu median intercept.
fn theil_sen(points: &[(f32, f32)]) -> Option<(f32, f32)> {
    if points.len() < 2 {
        return None;
    }
    let mut slopes = Vec::with_capacity(points.len() * (points.len() - 1) / 2);
    for i in 0..points.len() {
        for j in (i + 1)..points.len() {
            let dx = points[j].0 - points[i].0;
            if dx.abs() < 1e-6 {
                continue;
            }
            slopes.push((points[j].1 - points[i].1) / dx);
        }
    }
    if slopes.is_empty() {
        return None;
    }
    let a = median(&mut slopes);
    let mut intercepts: Vec<f32> = points.iter().map(|p| p.1 - a * p.0).collect();
    let b = median(&mut intercepts);
    Some((a, b))
}

fn filter_near(points: &[(f32, f32)], tolerance: f32) -> Vec<(f32, f32)> {
    if points.is_empty() {
        return Vec::new();
    }
    let mut vals: Vec<f32> = points.iter().map(|p| p.1).collect();
    let m = median(&mut vals);
    points
        .iter()
        .copied()
        .filter(|p| (p.1 - m).abs() <= tolerance)
        .collect()
}

/// Iteratif: ambil hanya titik yang dekat dengan garis hasil fit sebelumnya, lalu
/// fit ulang. Ini jauh lebih tahan terhadap garis teks / bayangan di sekitar kertas.
fn polish_line(points: &[(f32, f32)], initial: (f32, f32), tolerance: f32) -> (f32, f32) {
    let mut fit = initial;
    for _ in 0..3 {
        let near: Vec<(f32, f32)> = points
            .iter()
            .copied()
            .filter(|(x, y)| (y - (fit.0 * x + fit.1)).abs() <= tolerance)
            .collect();
        if near.len() < 8 {
            break;
        }
        let Some(next) = theil_sen(&near) else { break };
        let settled = (next.0 - fit.0).abs() < 1e-5 && (next.1 - fit.1).abs() < 1e-3;
        fit = next;
        if settled {
            break;
        }
    }
    fit
}

fn is_valid_quad(pts: &[Point; 4], w: f32, h: f32) -> bool {
    if polygon_area(pts) < 0.18 * w * h {
        return false;
    }
    for p in pts {
        if !p.x.is_finite() || !p.y.is_finite() {
            return false;
        }
        if p.x < -0.05 * w || p.x > 1.05 * w || p.y < -0.05 * h || p.y > 1.05 * h {
            return false;
        }
    }
    // Cek konveksitas: semua cross product harus bertanda sama.
    let mut signs = Vec::with_capacity(4);
    for i in 0..4 {
        let a = pts[i];
        let b = pts[(i + 1) % 4];
        let c = pts[(i + 2) % 4];
        let cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x);
        if cross.abs() > 1e-3 {
            signs.push(cross > 0.0);
        }
    }
    signs.first().map_or(false, |first| signs.iter().all(|s| s == first))
}

/// Deteksi 4 sudut kertas. Mengembalikan koordinat normal (0..1).
pub fn detect_quad(jpeg: &[u8]) -> Result<Quad, String> {
    let img = load_from_memory_with_format(jpeg, ImageFormat::Jpeg)
        .map_err(|e| format!("Gagal membaca gambar: {}", e))?;
    let full = img.to_luma8();
    let (gray, _) = downscale_gray(&full, 1200);
    let blurred = gaussian_blur(&gray, 2);
    let edges = sobel(&blurred);
    let w = edges.w as f32;
    let h = edges.h as f32;

    let mut left = Vec::new();
    let mut right = Vec::new();
    let y0 = (h * 0.04) as u32;
    let y1 = (h * 0.96) as u32;
    for y in y0..y1 {
        let mut best = 0f32;
        let mut bx = 0f32;
        for x in 0..(w * 0.45) as u32 {
            let v = edges.get(x as i32, y as i32);
            if v > best {
                best = v;
                bx = x as f32;
            }
        }
        if best > 20.0 {
            left.push((y as f32, bx));
        }

        let mut best = 0f32;
        let mut bx = w - 1.0;
        for x in ((w * 0.55) as u32)..edges.w {
            let v = edges.get(x as i32, y as i32);
            if v > best {
                best = v;
                bx = x as f32;
            }
        }
        if best > 20.0 {
            right.push((y as f32, bx));
        }
    }

    let mut top = Vec::new();
    let mut bottom = Vec::new();
    let x0 = (w * 0.04) as u32;
    let x1 = (w * 0.96) as u32;
    for x in x0..x1 {
        let mut best = 0f32;
        let mut by = 0f32;
        for y in 0..(h * 0.45) as u32 {
            let v = edges.get(x as i32, y as i32);
            if v > best {
                best = v;
                by = y as f32;
            }
        }
        if best > 20.0 {
            top.push((x as f32, by));
        }

        let mut best = 0f32;
        let mut by = h - 1.0;
        for y in ((h * 0.55) as u32)..edges.h {
            let v = edges.get(x as i32, y as i32);
            if v > best {
                best = v;
                by = y as f32;
            }
        }
        if best > 20.0 {
            bottom.push((x as f32, by));
        }
    }

    let fallback = || Quad::full().inset(0.005);
    if left.len() < 12 || right.len() < 12 || top.len() < 12 || bottom.len() < 12 {
        return Ok(fallback());
    }

    let left_fit = theil_sen(&filter_near(&left, w * 0.15)).map(|f| polish_line(&left, f, w * 0.05));
    let right_fit = theil_sen(&filter_near(&right, w * 0.15)).map(|f| polish_line(&right, f, w * 0.05));
    let top_fit = theil_sen(&filter_near(&top, h * 0.15)).map(|f| polish_line(&top, f, h * 0.05));
    let bottom_fit = theil_sen(&filter_near(&bottom, h * 0.15)).map(|f| polish_line(&bottom, f, h * 0.05));
    let (Some(ll), Some(rl), Some(tt), Some(bb)) =
        (left_fit, right_fit, top_fit, bottom_fit)
    else {
        return Ok(fallback());
    };

    let tl = intersect_x_of_y(ll, tt);
    let tr = intersect_x_of_y(rl, tt);
    let br = intersect_x_of_y(rl, bb);
    let bl = intersect_x_of_y(ll, bb);
    let (Some(tl), Some(tr), Some(br), Some(bl)) = (tl, tr, br, bl) else {
        return Ok(fallback());
    };

    let quad_px = [tl, tr, br, bl];
    if !is_valid_quad(&quad_px, w, h) {
        return Ok(fallback());
    }

    let mut result = Quad {
        pts: [
            Point { x: tl.x / w, y: tl.y / h },
            Point { x: tr.x / w, y: tr.y / h },
            Point { x: br.x / w, y: br.y / h },
            Point { x: bl.x / w, y: bl.y / h },
        ],
    }
    .inset(0.008);

    for p in &mut result.pts {
        p.x = p.x.clamp(0.0, 1.0);
        p.y = p.y.clamp(0.0, 1.0);
    }
    Ok(result)
}

fn percentile(hist: &[u32; 256], total: u32, q: f32) -> i32 {
    let target = (total as f32 * q).floor() as u32;
    let mut acc = 0u32;
    for (i, &count) in hist.iter().enumerate() {
        acc += count;
        if acc >= target {
            return i as i32;
        }
    }
    255
}

fn contrast_stretch(gray: &GrayImage) -> GrayImage {
    let mut hist = [0u32; 256];
    for p in gray.pixels() {
        hist[p.0[0] as usize] += 1;
    }
    let total = gray.width() * gray.height();
    let lo = percentile(&hist, total, 0.02);
    let hi = percentile(&hist, total, 0.98);
    let range = (hi - lo).max(1);
    GrayImage::from_fn(gray.width(), gray.height(), |x, y| {
        let v = gray.get_pixel(x, y).0[0] as i32;
        let out = ((v - lo) * 255) as f32 / range as f32;
        Luma([out.round().clamp(0.0, 255.0) as u8])
    })
}

fn adaptive_threshold(gray: &GrayImage) -> GrayImage {
    let (w, h) = gray.dimensions();
    let stride = (w + 1) as usize;
    let mut integral = vec![0u64; stride * (h + 1) as usize];
    for y in 0..h {
        for x in 0..w {
            integral[(y + 1) as usize * stride + (x + 1) as usize] = integral[y as usize * stride + (x + 1) as usize]
                + integral[(y + 1) as usize * stride + x as usize]
                - integral[y as usize * stride + x as usize]
                + gray.get_pixel(x, y).0[0] as u64;
        }
    }
    let radius = (((w.min(h) as f32) * 0.06) as i32).clamp(8, 40);
    let offset = 12i32;
    GrayImage::from_fn(w, h, |x, y| {
        let x0 = (x as i32 - radius).max(0) as usize;
        let x1 = (x as i32 + radius).min(w as i32 - 1) as usize;
        let y0 = (y as i32 - radius).max(0) as usize;
        let y1 = (y as i32 + radius).min(h as i32 - 1) as usize;
        // Integral image memakai indeks 1-based: integral[y][x] = jumlah piksel
        // pada wilayah 0..x, 0..y (eksklusif). Jadi pakai x1+1 / y1+1.
        let sum = integral[(y1 + 1) * stride + (x1 + 1)]
            - integral[y0 * stride + (x1 + 1)]
            - integral[(y1 + 1) * stride + x0]
            + integral[y0 * stride + x0];
        let count = ((x1 - x0 + 1) * (y1 - y0 + 1)) as u64;
        let mean = sum / count;
        let value = gray.get_pixel(x, y).0[0] as i32;
        Luma([if value as u64 + offset as u64 > mean { 255 } else { 0 }])
    })
}

fn sample_rgb(img: &RgbImage, x: f32, y: f32) -> [u8; 3] {
    let w = img.width() as i32;
    let h = img.height() as i32;
    let x0 = x.floor() as i32;
    let y0 = y.floor() as i32;
    let x1 = x0 + 1;
    let y1 = y0 + 1;
    let fx = x - x0 as f32;
    let fy = y - y0 as f32;
    let at = |px: i32, py: i32, c: usize| -> f32 {
        let xx = px.clamp(0, w - 1) as u32;
        let yy = py.clamp(0, h - 1) as u32;
        img.get_pixel(xx, yy).0[c] as f32
    };
    let mut out = [0u8; 3];
    for c in 0..3 {
        let top = at(x0, y0, c) * (1.0 - fx) + at(x1, y0, c) * fx;
        let bottom = at(x0, y1, c) * (1.0 - fx) + at(x1, y1, c) * fx;
        out[c] = (top * (1.0 - fy) + bottom * fy).round().clamp(0.0, 255.0) as u8;
    }
    out
}

fn encode_rgb(img: &RgbImage, quality: u8) -> Result<Vec<u8>, String> {
    let mut buf = Vec::new();
    {
        let mut enc = JpegEncoder::new_with_quality(&mut buf, quality);
        enc.encode(img.as_raw(), img.width(), img.height(), ColorType::Rgb8)
            .map_err(|e| format!("Gagal encode JPEG: {}", e))?;
    }
    Ok(buf)
}

fn encode_gray(img: &GrayImage, quality: u8) -> Result<Vec<u8>, String> {
    let mut buf = Vec::new();
    {
        let mut enc = JpegEncoder::new_with_quality(&mut buf, quality);
        enc.encode(img.as_raw(), img.width(), img.height(), ColorType::L8)
            .map_err(|e| format!("Gagal encode JPEG: {}", e))?;
    }
    Ok(buf)
}

/// mode: 0 = warna asli, 1 = grayscale, 2 = contrast, 3 = binarized, 4 = warna tajam.
pub fn enhance(
    jpeg: &[u8],
    quad: &Quad,
    mode: i32,
    quality: u8,
) -> Result<Vec<u8>, String> {
    let img = load_from_memory_with_format(jpeg, ImageFormat::Jpeg)
        .map_err(|e| format!("Gagal membaca gambar: {}", e))?;
    let (w, h) = img.dimensions();
    let src = quad.scaled(w as f32, h as f32);

    let tw = distance(src[0], src[1]).max(distance(src[3], src[2]));
    let th = distance(src[0], src[3]).max(distance(src[1], src[2]));
    if !tw.is_finite() || !th.is_finite() || tw < 8.0 || th < 8.0 {
        return Err("Sudut dokumen tidak valid".to_string());
    }

    let long = tw.max(th);
    let factor = if long < 1200.0 {
        1200.0 / long
    } else if long > 2600.0 {
        2600.0 / long
    } else {
        1.0
    };
    let ow = (tw * factor).round().max(8.0) as u32;
    let oh = (th * factor).round().max(8.0) as u32;

    let dst = [
        Point { x: 0.0, y: 0.0 },
        Point { x: ow as f32, y: 0.0 },
        Point { x: ow as f32, y: oh as f32 },
        Point { x: 0.0, y: oh as f32 },
    ];
    let inverse = find_homography(&dst, &src)
        .ok_or_else(|| "Gagal menghitung transformasi perspektif".to_string())?;
    let rgb = img.to_rgb8();

    // Putih sebagai default supaya area di luar kuad tidak jadi garis hitam.
    let mut warped = RgbImage::from_fn(ow, oh, |_, _| Rgb([255, 255, 255]));
    for y in 0..oh {
        for x in 0..ow {
            let p = apply_homography(
                &inverse,
                Point { x: x as f32 + 0.5, y: y as f32 + 0.5 },
            );
            if let Some(p) = p {
                if p.x >= 0.0 && p.y >= 0.0 && p.x < w as f32 && p.y < h as f32 {
                    warped.put_pixel(x, y, Rgb(sample_rgb(&rgb, p.x, p.y)));
                }
            }
        }
    }

    match mode {
        0 => encode_rgb(&warped, quality),
        1 => {
            let gray = GrayImage::from_fn(ow, oh, |x, y| {
                let p = warped.get_pixel(x, y).0;
                Luma([(0.299 * p[0] as f32 + 0.587 * p[1] as f32 + 0.114 * p[2] as f32)
                    .round() as u8])
            });
            encode_gray(&gray, quality)
        }
        2 => {
            let gray = GrayImage::from_fn(ow, oh, |x, y| {
                let p = warped.get_pixel(x, y).0;
                Luma([(0.299 * p[0] as f32 + 0.587 * p[1] as f32 + 0.114 * p[2] as f32)
                    .round() as u8])
            });
            encode_gray(&contrast_stretch(&gray), quality)
        }
        3 => {
            let gray = GrayImage::from_fn(ow, oh, |x, y| {
                let p = warped.get_pixel(x, y).0;
                Luma([(0.299 * p[0] as f32 + 0.587 * p[1] as f32 + 0.114 * p[2] as f32)
                    .round() as u8])
            });
            encode_gray(&adaptive_threshold(&gray), quality)
        }
        4 => {
            let boosted = RgbImage::from_fn(ow, oh, |x, y| {
                let p = warped.get_pixel(x, y).0;
                let luma = 0.299 * p[0] as f32 + 0.587 * p[1] as f32 + 0.114 * p[2] as f32;
                let mut out = [0u8; 3];
                for c in 0..3 {
                    let sat = luma + 1.25 * (p[c] as f32 - luma);
                    let con = 128.0 + 1.15 * (sat - 128.0);
                    out[c] = con.round().clamp(0.0, 255.0) as u8;
                }
                Rgb(out)
            });
            encode_rgb(&boosted, quality)
        }
        _ => encode_rgb(&warped, quality),
    }
}
