package com.actividad3.pdfcompressor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Punto de entrada del microservicio de compresion de PDF.
 */
@SpringBootApplication
public class PdfCompressorApplication {

    public static void main(String[] args) {
        SpringApplication.run(PdfCompressorApplication.class, args);
    }
}
