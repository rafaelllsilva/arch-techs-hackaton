package br.com.fiap.fiapx.video.infraestrutura;

import br.com.fiap.fiapx.video.aplicacao.RepositorioDeVideos;
import br.com.fiap.fiapx.video.dominio.Video;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class RepositorioDeVideosJpa implements RepositorioDeVideos {
    private final EntityManager entidades;

    RepositorioDeVideosJpa(EntityManager entidades) {
        this.entidades = entidades;
    }

    @Override
    @Transactional
    public void adicionar(Video video) {
        entidades.persist(new VideoPersistido(video));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Video> buscarDoUsuario(UUID videoId, UUID usuarioId) {
        return entidades.createQuery("""
                select v from VideoPersistido v
                where v.id = :videoId and v.usuarioId = :usuarioId
                """, VideoPersistido.class)
                .setParameter("videoId", videoId)
                .setParameter("usuarioId", usuarioId)
                .getResultList().stream().findFirst().map(VideoPersistido::paraDominio);
    }
}
