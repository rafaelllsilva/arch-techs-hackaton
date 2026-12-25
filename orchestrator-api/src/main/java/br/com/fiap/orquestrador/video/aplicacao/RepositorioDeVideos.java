package br.com.fiap.orquestrador.video.aplicacao;

import br.com.fiap.orquestrador.video.dominio.Video;
import java.util.Optional;
import java.util.UUID;

public interface RepositorioDeVideos {
    void adicionar(Video video);
    Optional<Video> buscarDoUsuario(UUID videoId, UUID usuarioId);
}
