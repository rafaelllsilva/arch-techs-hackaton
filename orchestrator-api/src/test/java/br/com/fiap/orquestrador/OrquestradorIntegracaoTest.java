package br.com.fiap.orquestrador;

import br.com.fiap.orquestrador.video.dominio.Video;
import br.com.fiap.orquestrador.video.aplicacao.RepositorioDeVideos;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DuplicateKeyException;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureObservability
class OrquestradorIntegracaoTest {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> banco = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired EntityManager entidades;
    @Autowired JdbcTemplate sql;
    @Autowired MockMvc http;
    @Autowired RepositorioDeVideos videos;

    @Test
    @Transactional
    void consultaVideoSomentePeloProprietario() {
        UUID usuario = UUID.randomUUID();
        sql.update("insert into users (id, email, senha_hash) values (?, 'ana@example.org', 'teste')", usuario);
        var video = Video.novo(usuario, "aula.mov", "mov");
        videos.adicionar(video);
        entidades.flush();
        entidades.clear();
        assertThat(videos.buscarDoUsuario(video.id(), usuario)).contains(video);
        assertThat(videos.buscarDoUsuario(video.id(), UUID.randomUUID())).isEmpty();
    }

    @Test
    @Transactional
    void impedeRegistrarOMesmoEventoDuasVezes() {
        UUID usuario = UUID.randomUUID();
        sql.update("insert into users (id, email, senha_hash) values (?, 'bia@example.org', 'teste')", usuario);
        var video = Video.novo(usuario, "aula.mov", "mov");
        videos.adicionar(video);
        entidades.flush();
        UUID evento = UUID.randomUUID();
        String inserir = "insert into processed_events (evento_id, video_id) values (?, ?)";
        sql.update(inserir, evento, video.id());
        assertThatThrownBy(() -> sql.update(inserir, evento, video.id())).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void aplicaMigracoesEmBancoVazio() {
        assertThat(sql.queryForList("select tablename from pg_tables where schemaname = 'public'", String.class))
                .contains("users", "videos", "outbox_events", "processed_events", "flyway_schema_history");
    }

    @Test
    void respondeEmPortuguesParaRecursoInexistente() throws Exception {
        http.perform(get("/inexistente"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Recurso não encontrado."));
    }

    @Test
    void expoeSaudeEMetricas() throws Exception {
        http.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        http.perform(get("/actuator/prometheus")).andExpect(status().isOk());
    }
}
