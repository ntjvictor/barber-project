package com.barber.backend.service;

import com.barber.backend.exception.ApiException;
import com.barber.backend.tenant.TenantContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;

/**
 * Salva imagens (logo, fotos) numa pasta do servidor: uploads/{barbeariaId}/{código}.jpg
 *
 * ⚠️ TEMPORÁRIO: antes de colocar no ar, trocar por um serviço de imagens (ex.: Cloudinary),
 * porque o disco do servidor pode ser apagado a cada nova versão publicada.
 */
@Service
public class UploadService {

    private static final long TAMANHO_MAXIMO = 5L * 1024 * 1024; // 5 MB

    private final Path pasta;

    public UploadService(@Value("${app.uploads.dir}") String pasta) {
        this.pasta = Path.of(pasta).toAbsolutePath().normalize();
    }

    public Path getPasta() {
        return pasta;
    }

    /** Devolve o caminho público da imagem, ex.: /uploads/1/3f2a...jpg */
    public String salvarImagem(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw ApiException.invalido("Escolha uma imagem.");
        }
        if (arquivo.getSize() > TAMANHO_MAXIMO) {
            throw ApiException.invalido("A imagem pode ter no máximo 5 MB.");
        }

        try {
            byte[] inicio;
            try (InputStream in = arquivo.getInputStream()) {
                inicio = in.readNBytes(12);
            }
            // Confere o tipo pelo conteúdo do arquivo, não pelo nome (que pode ser falso).
            String extensao = detectarTipo(inicio);
            if (extensao == null) {
                throw ApiException.invalido("Formato não aceito. Use JPG, PNG ou WEBP.");
            }

            Long barbeariaId = TenantContext.get();
            Path destino = pasta.resolve(String.valueOf(barbeariaId));
            Files.createDirectories(destino);
            String nome = UUID.randomUUID() + "." + extensao;
            try (InputStream tudo = arquivo.getInputStream()) {
                Files.copy(tudo, destino.resolve(nome));
            }
            return "/uploads/" + barbeariaId + "/" + nome;
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível salvar a imagem", e);
        }
    }

    private static String detectarTipo(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (b.length >= 8 && Arrays.equals(Arrays.copyOf(b, 8),
                new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'})) {
            return "png";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "webp";
        }
        return null;
    }
}
