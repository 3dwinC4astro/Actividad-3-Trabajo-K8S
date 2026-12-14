package com.actividad3.pdfcompressor;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Random;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class PdfControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void healthResponde() throws Exception {
        mvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void infoMuestraElEntorno() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.environment").value("local"));
    }

    @Test
    void comprimeUnPdfConImagen() throws Exception {
        byte[] pdf = crearPdfConImagen();
        MockMultipartFile file = new MockMultipartFile("file", "prueba.pdf", "application/pdf", pdf);

        MvcResult result = mvc.perform(multipart("/api/compress").file(file).param("quality", "0.4"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();

        byte[] comprimido = result.getResponse().getContentAsByteArray();
        assertTrue(comprimido.length < pdf.length, "El PDF comprimido deberia pesar menos que el original");
    }

    @Test
    void rechazaArchivosQueNoSonPdf() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "nota.txt", "text/plain", "hola".getBytes());
        mvc.perform(multipart("/api/compress").file(file))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rechazaCalidadFueraDeRango() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "prueba.pdf", "application/pdf", crearPdfConImagen());
        mvc.perform(multipart("/api/compress").file(file).param("quality", "3"))
                .andExpect(status().isBadRequest());
    }

    /** Genera un PDF de una pagina con una imagen grande sin comprimir (PNG sin perdida). */
    private byte[] crearPdfConImagen() throws Exception {
        BufferedImage img = new BufferedImage(1200, 900, BufferedImage.TYPE_INT_RGB);
        Random random = new Random(42);
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                // Degradado con algo de ruido, parecido a una foto
                int r = (x * 255 / img.getWidth() + random.nextInt(30)) % 256;
                int g = (y * 255 / img.getHeight() + random.nextInt(30)) % 256;
                img.setRGB(x, y, (r << 16) | (g << 8) | 128);
            }
        }

        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            PDImageXObject pdImage = LosslessFactory.createFromImage(doc, img);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.drawImage(pdImage, 50, 200, 500, 375);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }
}
