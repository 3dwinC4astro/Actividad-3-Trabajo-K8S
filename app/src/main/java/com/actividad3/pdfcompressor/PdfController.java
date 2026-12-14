package com.actividad3.pdfcompressor;

import java.io.IOException;
import java.net.InetAddress;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Endpoints del microservicio.
 *
 *  GET  /              informacion del servicio (entorno, version, pod)
 *  GET  /health        liveness probe de Kubernetes
 *  GET  /ready         readiness probe de Kubernetes
 *  POST /api/compress  recibe un PDF (campo "file") y devuelve el PDF comprimido
 */
@RestController
public class PdfController {

    private final PdfCompressionService compressionService;

    // Estos valores llegan como variables de entorno desde el ConfigMap del chart de Helm
    @Value("${app.environment}")
    private String environment;

    @Value("${app.version}")
    private String version;

    @Value("${app.message}")
    private String message;

    @Value("${compression.default-quality:0.5}")
    private float defaultQuality;

    public PdfController(PdfCompressionService compressionService) {
        this.compressionService = compressionService;
    }

    @GetMapping("/")
    public Map<String, Object> info() throws IOException {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("service", "pdf-compressor");
        info.put("message", message);
        info.put("environment", environment);
        info.put("version", version);
        // Nombre del pod: sirve para ver que responden distintas replicas
        info.put("hostname", InetAddress.getLocalHost().getHostName());
        info.put("usage", "POST /api/compress con un PDF en el campo 'file' (opcional: quality entre 0.1 y 1.0)");
        return info;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }

    @GetMapping("/ready")
    public Map<String, String> ready() {
        return Map.of("status", "READY");
    }

    @PostMapping(value = "/api/compress", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> compress(@RequestParam("file") MultipartFile file,
                                      @RequestParam(value = "quality", required = false) Float quality) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No se envio ningun archivo"));
        }

        float q = quality != null ? quality : defaultQuality;
        if (q < 0.1f || q > 1.0f) {
            return ResponseEntity.badRequest().body(Map.of("error", "quality debe estar entre 0.1 y 1.0"));
        }

        byte[] original;
        byte[] compressed;
        try {
            original = file.getBytes();
            compressed = compressionService.compress(original, q);
        } catch (IOException e) {
            // PDFBox lanza IOException cuando el archivo no es un PDF valido
            return ResponseEntity.badRequest().body(Map.of("error", "El archivo no es un PDF valido"));
        }

        String name = file.getOriginalFilename() != null ? file.getOriginalFilename() : "documento.pdf";

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("comprimido-" + name).build().toString())
                // Tamanos en cabeceras para ver cuanto se redujo
                .header("X-Original-Size", String.valueOf(original.length))
                .header("X-Compressed-Size", String.valueOf(compressed.length))
                .body(compressed);
    }
}
