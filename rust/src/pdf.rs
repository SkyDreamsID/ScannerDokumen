//! Penyusun PDF 1.4 tanpa dependency eksternal.
//! JPEG hasil enhancement disisipkan langsung sebagai XObject /DCTDecode,
//! sehingga tidak ada encode ulang dan tidak ada biaya lisensi.

use std::io::Write;

const PAGE_W: f32 = 595.28; // A4 poin
const PAGE_H: f32 = 841.89;

fn jpeg_info(data: &[u8]) -> Option<(u32, u32, u8)> {
    if data.len() < 4 || data[0] != 0xFF || data[1] != 0xD8 {
        return None;
    }
    let mut i = 2usize;
    while i + 4 <= data.len() {
        if data[i] != 0xFF {
            i += 1;
            continue;
        }
        while i < data.len() && data[i] == 0xFF {
            i += 1;
        }
        if i >= data.len() {
            break;
        }
        let marker = data[i];
        i += 1;
        if marker == 0xD8 || marker == 0xD9 || marker == 0x01 || (0xD0..=0xD7).contains(&marker) {
            continue;
        }
        if i + 2 > data.len() {
            break;
        }
        let len = ((data[i] as usize) << 8) | data[i + 1] as usize;
        if len < 2 || i + len > data.len() {
            break;
        }
        let is_sof = matches!(
            marker,
            0xC0 | 0xC1 | 0xC2 | 0xC3 | 0xC5 | 0xC6 | 0xC7 | 0xC9 | 0xCA | 0xCB | 0xCD | 0xCE | 0xCF
        );
        if is_sof && i + 7 < data.len() {
            let h = ((data[i + 3] as u32) << 8) | data[i + 4] as u32;
            let w = ((data[i + 5] as u32) << 8) | data[i + 6] as u32;
            let components = data[i + 7];
            return Some((w, h, components));
        }
        i += len;
    }
    None
}

/// Tulis teks ke buffer dengan encoding WinAnsi + escaping string PDF.
fn push_pdf_text(out: &mut Vec<u8>, text: &str) {
    for c in text.chars() {
        let u = c as u32;
        let b = if u < 0x80 {
            u as u8
        } else if (0xA0..=0xFF).contains(&u) {
            u as u8
        } else {
            match c {
                '\u{20AC}' => 0x80,
                '\u{201A}' => 0x82,
                '\u{0192}' => 0x83,
                '\u{201E}' => 0x84,
                '\u{2026}' => 0x85,
                '\u{2020}' => 0x86,
                '\u{2021}' => 0x87,
                '\u{02C6}' => 0x88,
                '\u{2030}' => 0x89,
                '\u{0160}' => 0x8A,
                '\u{2039}' => 0x8B,
                '\u{0152}' => 0x8C,
                '\u{017D}' => 0x8E,
                '\u{2018}' => 0x91,
                '\u{2019}' => 0x92,
                '\u{201C}' => 0x93,
                '\u{201D}' => 0x94,
                '\u{2022}' => 0x95,
                '\u{2013}' => 0x96,
                '\u{2014}' => 0x97,
                '\u{02DC}' => 0x98,
                '\u{2122}' => 0x99,
                '\u{0161}' => 0x9A,
                '\u{203A}' => 0x9B,
                '\u{0153}' => 0x9C,
                '\u{017E}' => 0x9E,
                '\u{0178}' => 0x9F,
                _ => b'?',
            }
        };
        match b {
            b'\\' => out.extend_from_slice(b"\\\\"),
            b'(' => out.extend_from_slice(b"\\("),
            b')' => out.extend_from_slice(b"\\)"),
            0x20..=0x7E | 0xA0..=0xFF => out.push(b),
            _ => out.push(b'?'),
        }
    }
}

/// Format satu baris layer teks: "x,y,w,h\tteks" (koordinat normal 0..1).
fn parse_layer(line: &str) -> Option<(f32, f32, f32, f32, &str)> {
    let (coords, text) = line.split_once('\t')?;
    let mut it = coords.split(',');
    let x: f32 = it.next()?.parse().ok()?;
    let y: f32 = it.next()?.parse().ok()?;
    let w: f32 = it.next()?.parse().ok()?;
    let h: f32 = it.next()?.parse().ok()?;
    Some((x, y, w, h, text))
}

fn build_content(img_w: u32, img_h: u32, lines: &[String]) -> Vec<u8> {
    let margin = 18.0f32;
    let avail_w = PAGE_W - 2.0 * margin;
    let avail_h = PAGE_H - 2.0 * margin;
    let scale = (avail_w / img_w as f32).min(avail_h / img_h as f32);
    let dw = img_w as f32 * scale;
    let dh = img_h as f32 * scale;
    let ox = (PAGE_W - dw) / 2.0;
    let oy = (PAGE_H - dh) / 2.0;

    let mut out = Vec::new();
    write!(out, "q {:.3} 0 0 {:.3} {:.3} {:.3} cm /Im0 Do Q\n", dw, dh, ox, oy).unwrap();
    out.extend_from_slice(b"BT\n");
    for line in lines {
        let Some((x, y, w, h, text)) = parse_layer(line) else {
            continue;
        };
        if text.trim().is_empty() {
            continue;
        }
        let px = (ox + x * dw).clamp(0.0, PAGE_W);
        let py = (PAGE_H - (oy + (y + h) * dh)).clamp(0.0, PAGE_H);
        let size = (h * dh * 0.95).clamp(5.0, 26.0);
        let _ = w; // lebar kotak tidak dipakai untuk font monospace Helvetica
        write!(out, "/F1 {:.2} Tf 3 Tr 1 0 0 1 {:.2} {:.2} Tm (", size, px, py).unwrap();
        push_pdf_text(&mut out, text);
        out.extend_from_slice(b") Tj\n");
    }
    out.extend_from_slice(b"ET\n");
    out
}

struct PdfBuilder {
    buf: Vec<u8>,
    offsets: Vec<usize>,
}

impl PdfBuilder {
    fn new() -> Self {
        let mut buf = Vec::new();
        buf.extend_from_slice(b"%PDF-1.4\n%\xE2\xE3\xCF\xD3\n");
        Self {
            buf,
            offsets: Vec::new(),
        }
    }

    fn add(&mut self, body: Vec<u8>) -> usize {
        let id = self.offsets.len() + 1;
        self.offsets.push(self.buf.len());
        write!(self.buf, "{} 0 obj\n", id).unwrap();
        self.buf.extend_from_slice(&body);
        self.buf.extend_from_slice(b"\nendobj\n");
        id
    }

    fn finish(mut self, root: usize) -> Vec<u8> {
        let xref = self.buf.len();
        let size = self.offsets.len() + 1;
        write!(self.buf, "xref\n0 {}\n", size).unwrap();
        self.buf.extend_from_slice(b"0000000000 65535 f \n");
        for &offset in &self.offsets {
            write!(self.buf, "{:010} 00000 n \n", offset).unwrap();
        }
        write!(
            self.buf,
            "trailer\n<< /Size {} /Root {} 0 R >>\nstartxref\n{}\n%%EOF\n",
            size, root, xref
        )
        .unwrap();
        self.buf
    }
}

pub fn build_pdf(images: &[Vec<u8>], layers: &[Vec<String>]) -> Result<Vec<u8>, String> {
    if images.is_empty() {
        return Err("Tidak ada halaman untuk diekspor".to_string());
    }
    let count = images.len();
    let font_id = 3usize;
    let page_ids: Vec<usize> = (0..count).map(|i| 4 + i * 3).collect();
    let empty_layer: Vec<String> = Vec::new();

    let mut pdf = PdfBuilder::new();
    pdf.add(b"<< /Type /Catalog /Pages 2 0 R >>".to_vec());
    let kids = page_ids
        .iter()
        .map(|id| format!("{} 0 R", id))
        .collect::<Vec<_>>()
        .join(" ");
    pdf.add(format!("<< /Type /Pages /Kids [{}] /Count {} >>", kids, count).into_bytes());
    pdf.add(
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"
            .to_vec(),
    );

    for i in 0..count {
        let page_id = 4 + i * 3;
        let content_id = page_id + 1;
        let image_id = page_id + 2;

        let (w, h, components) = jpeg_info(&images[i])
            .ok_or_else(|| format!("JPEG halaman {} tidak valid", i + 1))?;
        let colorspace = match components {
            1 => "DeviceGray",
            3 => "DeviceRGB",
            4 => "DeviceCMYK",
            other => {
                return Err(format!(
                    "ColorSpace JPEG tidak didukung: {} komponen",
                    other
                ))
            }
        };

        let page_dict = format!(
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 {:.2} {:.2}] \
             /Resources << /XObject << /Im0 {} 0 R >> /Font << /F1 {} 0 R >> >> \
             /Contents {} 0 R >>",
            PAGE_W, PAGE_H, image_id, font_id, content_id
        );

        let layer = layers.get(i).unwrap_or(&empty_layer);
        let content = build_content(w, h, layer);
        let mut content_body = format!("<< /Length {} >>\nstream\n", content.len()).into_bytes();
        content_body.extend_from_slice(&content);
        content_body.extend_from_slice(b"\nendstream");

        let mut image_body = format!(
            "<< /Type /XObject /Subtype /Image /Width {} /Height {} /ColorSpace {} \
             /BitsPerComponent 8 /Filter /DCTDecode /Length {} >>\nstream\n",
            w,
            h,
            colorspace,
            images[i].len()
        )
        .into_bytes();
        image_body.extend_from_slice(&images[i]);
        image_body.extend_from_slice(b"\nendstream");

        // Jangan taruh pdf.add() di dalam debug_assert_eq!: pada build release
        // macro debug_assert tidak mengevaluasi argumennya, jadi objeknya
        // tidak akan pernah ditulis ke PDF.
        assert_eq!(pdf.add(page_dict.into_bytes()), page_id);
        assert_eq!(pdf.add(content_body), content_id);
        assert_eq!(pdf.add(image_body), image_id);
    }

    Ok(pdf.finish(1))
}

#[cfg(test)]
mod tests {
    use super::*;
    use image::{codecs::jpeg::JpegEncoder, ColorType, RgbImage};

    #[test]
    fn membaca_ukuran_jpeg() {
        let img = RgbImage::new(37, 19);
        let mut bytes = Vec::new();
        {
            let mut enc = JpegEncoder::new_with_quality(&mut bytes, 80);
            enc.encode(img.as_raw(), img.width(), img.height(), ColorType::Rgb8)
                .unwrap();
        }
        let (w, h, components) = jpeg_info(&bytes).expect("JPEG valid");
        assert_eq!((w, h, components), (37, 19, 3));
    }

    #[test]
    fn pdf_memiliki_xref_dan_eof() {
        let img = RgbImage::new(16, 16);
        let mut bytes = Vec::new();
        {
            let mut enc = JpegEncoder::new_with_quality(&mut bytes, 80);
            enc.encode(img.as_raw(), 16, 16, ColorType::Rgb8).unwrap();
        }
        let pdf = build_pdf(&[bytes], &[vec!["0.1,0.2,0.5,0.05\tHalo dunia".to_string()]])
            .expect("PDF harus terbentuk");
        let text = String::from_utf8_lossy(&pdf);
        assert!(text.starts_with("%PDF-1.4"));
        assert!(text.contains("xref"));
        assert!(text.trim_end().ends_with("%%EOF"));
        // Objek halaman, contents, dan image harus benar-benar ditulis.
        // Cek ini juga jalan di build release (debug_assert tidak cukup).
        assert!(text.contains("/Type /Page /Parent"));
        assert!(text.contains("/Subtype /Image"));
        assert!(text.contains("/Filter /DCTDecode"));
        assert_eq!(text.matches(" 0 obj\n").count(), 6);
    }

    #[test]
    fn pdf_multi_halaman_memiliki_semua_objek() {
        let mut images = Vec::new();
        for n in 0..2 {
            let mut bytes = Vec::new();
            {
                let img = RgbImage::new(20 + n, 12 + n);
                let mut enc = JpegEncoder::new_with_quality(&mut bytes, 80);
                enc.encode(img.as_raw(), img.width(), img.height(), ColorType::Rgb8)
                    .unwrap();
            }
            images.push(bytes);
        }
        let layers = vec![vec!["0.1,0.1,0.5,0.05\tHalaman satu".to_string()], vec![]];
        let pdf = build_pdf(&images, &layers).expect("PDF harus terbentuk");
        let text = String::from_utf8_lossy(&pdf);
        // 3 objek awal + 3 objek per halaman.
        assert_eq!(text.matches(" 0 obj\n").count(), 9);
        assert!(text.contains("/Kids [4 0 R 7 0 R]"));
        assert!(text.contains("/Count 2"));
        assert!(text.contains("/Type /Page /Parent 2 0 R"));
        assert_eq!(text.matches("/Subtype /Image").count(), 2);
    }
}
