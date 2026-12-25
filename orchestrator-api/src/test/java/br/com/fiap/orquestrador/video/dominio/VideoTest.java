package br.com.fiap.orquestrador.video.dominio;

import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class VideoTest {
    @Test
    void iniciaPendenteSemConfundirArquivosDeMesmoNome() {
        UUID usuario = UUID.randomUUID();
        var primeiro = Video.novo(usuario, "aula.mov", "mov");
        var segundo = Video.novo(usuario, "aula.mov", "mov");
        assertThat(primeiro.estado()).isEqualTo(EstadoVideo.PENDENTE);
        assertThat(primeiro.id()).isNotEqualTo(segundo.id());
        assertThat(primeiro.chaveOriginal()).isEqualTo("uploads/" + primeiro.id() + "/original.mov");
        assertThat(primeiro.chaveOriginal()).isNotEqualTo(segundo.chaveOriginal());
    }

    @Test
    void rejeitaExtensaoEmBranco() {
        assertThatIllegalArgumentException().isThrownBy(() -> Video.novo(UUID.randomUUID(), "aula.mov", "  "));
    }
}
