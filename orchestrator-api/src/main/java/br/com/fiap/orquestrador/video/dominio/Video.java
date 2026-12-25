package br.com.fiap.orquestrador.video.dominio;

import java.util.Objects;
import java.util.UUID;

public record Video(UUID id, UUID usuarioId, String nomeOriginal, String chaveOriginal, EstadoVideo estado) {
    public Video {
        Objects.requireNonNull(id);
        Objects.requireNonNull(usuarioId);
        Objects.requireNonNull(estado);
        if (nomeOriginal == null || nomeOriginal.isBlank()) {
            throw new IllegalArgumentException("Informe o nome do arquivo original.");
        }
        if (chaveOriginal == null || chaveOriginal.isBlank()) {
            throw new IllegalArgumentException("Informe a chave do vídeo original.");
        }
    }

    public static Video novo(UUID usuarioId, String nomeOriginal, String extensao) {
        if (extensao == null || !extensao.matches("[a-zA-Z0-9]+")) {
            throw new IllegalArgumentException("Informe a extensão do arquivo sem ponto.");
        }
        UUID id = UUID.randomUUID();
        String chaveOriginal = "uploads/" + id + "/original." + extensao;
        return new Video(id, usuarioId, nomeOriginal, chaveOriginal, EstadoVideo.PENDENTE);
    }
}
