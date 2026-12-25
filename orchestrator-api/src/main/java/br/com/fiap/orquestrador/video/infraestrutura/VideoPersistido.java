package br.com.fiap.orquestrador.video.infraestrutura;

import br.com.fiap.orquestrador.video.dominio.EstadoVideo;
import br.com.fiap.orquestrador.video.dominio.Video;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.UUID;

@Entity
@Table(name = "videos")
class VideoPersistido {
    @Id private UUID id;
    private UUID usuarioId;
    private String nomeOriginal;
    private String chaveOriginal;
    @Enumerated(EnumType.STRING)
    private EstadoVideo estado;
    @Version private Long versao;

    protected VideoPersistido() {}

    VideoPersistido(Video video) {
        id = video.id();
        usuarioId = video.usuarioId();
        nomeOriginal = video.nomeOriginal();
        chaveOriginal = video.chaveOriginal();
        estado = video.estado();
    }

    Video paraDominio() {
        return new Video(id, usuarioId, nomeOriginal, chaveOriginal, estado);
    }
}
