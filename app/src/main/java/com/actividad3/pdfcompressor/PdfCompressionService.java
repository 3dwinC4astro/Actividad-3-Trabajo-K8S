package com.actividad3.pdfcompressor;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Logica de compresion.
 *
 * Casi todo el peso de un PDF suele estar en las imagenes, asi que lo que hace
 * el servicio es recorrer las imagenes de cada pagina y volver a guardarlas como
 * JPEG con menos calidad (y mas pequenas si son muy grandes). Al guardar, PDFBox
 * ademas comprime la estructura del documento.
 */
@Service
public class PdfCompressionService {

    // Ancho maximo en pixeles de las imagenes despues de comprimir
    private final int maxImageWidth;

    public PdfCompressionService(@Value("${compression.max-image-width:1600}") int maxImageWidth) {
        this.maxImageWidth = maxImageWidth;
    }

    /**
     * Comprime un PDF.
     *
     * @param pdf     bytes del PDF original
     * @param quality calidad JPEG entre 0.1 (mas compresion) y 1.0
     * @return el PDF comprimido, o el original si no se pudo reducir
     */
    public byte[] compress(byte[] pdf, float quality) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            for (PDPage page : document.getPages()) {
                compressImages(document, page.getResources(), quality, 0);
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            byte[] result = out.toByteArray();

            // Si por algun motivo queda mas grande, devolvemos el original
            return result.length < pdf.length ? result : pdf;
        }
    }

    private void compressImages(PDDocument document, PDResources resources, float quality, int depth)
            throws IOException {
        // depth evita bucles infinitos en PDFs con formularios anidados
        if (resources == null || depth > 5) {
            return;
        }

        for (COSName name : resources.getXObjectNames()) {
            PDXObject xObject = resources.getXObject(name);

            if (xObject instanceof PDImageXObject image) {
                PDImageXObject compressed = compressImage(document, image, quality);
                if (compressed != null) {
                    resources.put(name, compressed);
                }
            } else if (xObject instanceof PDFormXObject form) {
                // Los formularios pueden tener sus propias imagenes dentro
                compressImages(document, form.getResources(), quality, depth + 1);
            }
        }
    }

    /**
     * Devuelve la imagen recomprimida, o null si no vale la pena cambiarla.
     */
    private PDImageXObject compressImage(PDDocument document, PDImageXObject image, float quality)
            throws IOException {
        // Las imagenes con transparencia se dejan igual para no romperlas
        if (image.getSoftMask() != null || image.isStencil()) {
            return null;
        }

        BufferedImage original = image.getImage();
        BufferedImage resized = resizeToRgb(original);

        PDImageXObject jpeg = JPEGFactory.createFromImage(document, resized, quality);

        // Solo se reemplaza si la nueva imagen pesa menos
        long before = image.getCOSObject().getLength();
        long after = jpeg.getCOSObject().getLength();
        return after < before ? jpeg : null;
    }

    /**
     * Reduce la imagen si supera el ancho maximo y la pasa a RGB (JPEG no admite alfa).
     */
    private BufferedImage resizeToRgb(BufferedImage source) {
        int width = source.getWidth();
        int height = source.getHeight();

        if (width > maxImageWidth) {
            height = Math.max(1, height * maxImageWidth / width);
            width = maxImageWidth;
        }

        BufferedImage rgb = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);
        g.drawImage(source, 0, 0, width, height, null);
        g.dispose();
        return rgb;
    }
}
