package br.com.fiap.fiapx.video.aplicacao;

import br.com.fiap.fiapx.video.dominio.Video;
import java.util.Optional;
import java.util.UUID;

public interface RepositorioDeVideos {
    void adicionar(Video video);
    Optional<Video> buscarDoUsuario(UUID videoId, UUID usuarioId);
}
