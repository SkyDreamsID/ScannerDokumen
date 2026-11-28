package com.rifki.scannerdokumen.util

import android.content.Context
import android.graphics.BitmapFactory
import com.rifki.scannerdokumen.ScanPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object DocxExporter {
    private const val CONTENT_TYPES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Default Extension="jpeg" ContentType="image/jpeg"/>
<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

    private const val ROOT_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

    suspend fun export(context: Context, pages: List<ScanPage>): File = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val file = File(directory, "laprak_word_$stamp.docx")

        ZipOutputStream(file.outputStream().buffered()).use { zip ->
            zip.writeEntry("[Content_Types].xml", CONTENT_TYPES)
            zip.writeEntry("_rels/.rels", ROOT_RELS)
            zip.writeEntry("word/_rels/document.xml.rels", relationshipsXml(pages.size))
            zip.writeEntry("word/document.xml", documentXml(pages))
            pages.forEachIndexed { index, page ->
                zip.writeEntry("word/media/image${index + 1}.jpeg", page.jpeg)
            }
        }
        file
    }

    private fun ZipOutputStream.writeEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun ZipOutputStream.writeEntry(name: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(name))
        write(bytes)
        closeEntry()
    }

    private fun relationshipsXml(count: Int): String {
        val writer = StringWriter()
        writer.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        writer.write("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..count) {
            writer.write(
                """<Relationship Id="rIdImg$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/image$i.jpeg"/>""",
            )
        }
        writer.write("</Relationships>")
        return writer.toString()
    }

    private fun documentXml(pages: List<ScanPage>): String {
        val writer = StringWriter()
        writer.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        writer.write(
            """<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" """ +
                """xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" """ +
                """xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" """ +
                """xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" """ +
                """xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">""",
        )
        writer.write("<w:body>")

        pages.forEachIndexed { index, page ->
            val bitmap = BitmapFactory.decodeByteArray(page.jpeg, 0, page.jpeg.size)
            val rawWidth = (bitmap?.width ?: 1200) * 9525L
            val rawHeight = (bitmap?.height ?: 1600) * 9525L
            val maxWidth = 5_500_000L
            val scale = if (rawWidth > maxWidth) maxWidth.toDouble() / rawWidth else 1.0
            val cx = (rawWidth * scale).toLong()
            val cy = (rawHeight * scale).toLong()
            val id = index + 1
            val rid = "rIdImg$id"

            writer.write(
                """<w:p><w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0">""" +
                    """<wp:extent cx="$cx" cy="$cy"/>""" +
                    """<wp:effectExtent l="0" t="0" r="0" b="0"/>""" +
                    """<wp:docPr id="$id" name="Halaman $id"/>""" +
                    """<a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">""" +
                    """<pic:pic><pic:nvPicPr><pic:cNvPr id="$id" name="image$id.jpeg"/>""" +
                    """<pic:cNvPicPr/></pic:nvPicPr>""" +
                    """<pic:blipFill><a:blip r:embed="$rid"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>""" +
                    """<pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm>""" +
                    """<a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr>""" +
                    """</pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>""",
            )

            val text = page.lines
                .joinToString(" ") { line ->
                    val idx = line.indexOf('\t')
                    val body = if (idx >= 0 && idx + 1 < line.length) line.substring(idx + 1) else line
                    body.replace('\n', ' ').trim()
                }
                .trim()
            if (text.isNotEmpty()) {
                writer.write("""<w:p><w:r><w:t xml:space="preserve">${escapeXml(text)}</w:t></w:r></w:p>""")
            }
        }

        writer.write(
            """<w:sectPr><w:pgSz w:w="11906" w:h="16838"/>""" +
                """<w:pgMar w:top="720" w:right="720" w:bottom="720" w:left="720" """ +
                """w:header="360" w:footer="360" w:gutter="0"/></w:sectPr>""",
        )
        writer.write("</w:body></w:document>")
        return writer.toString()
    }

    private fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
