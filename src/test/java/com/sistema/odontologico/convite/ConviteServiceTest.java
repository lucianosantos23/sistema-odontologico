package com.sistema.odontologico.convite;

import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.autenticacao.service.Perfil;
import com.sistema.odontologico.autenticacao.service.PerfilService;
import com.sistema.odontologico.convite.config.ConviteProperties;
import com.sistema.odontologico.convite.dtos.ConviteDtos.ConviteCriadoResponse;
import com.sistema.odontologico.convite.dtos.ConviteDtos.ConviteResumoResponse;
import com.sistema.odontologico.convite.entity.Convite;
import com.sistema.odontologico.convite.exception.ConviteInvalidoException;
import com.sistema.odontologico.convite.repository.ConviteRepository;
import com.sistema.odontologico.convite.service.ConviteService;
import com.sistema.odontologico.consultorio.entity.Consultorio;
import com.sistema.odontologico.dentista.entity.Dentist;
import com.sistema.odontologico.paciente.entity.Patient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConviteServiceTest {

    private static final Instant AGORA = Instant.parse("2026-11-01T12:00:00Z");
    private static final Long LOGIN_DENTISTA = 9L;

    private ConviteRepository repository;
    private PerfilService perfilService;
    private ConviteService service;
    private Dentist dentista;
    private Consultorio consultorio;

    @BeforeEach
    void setUp() {
        repository = mock(ConviteRepository.class);
        perfilService = mock(PerfilService.class);
        ConviteProperties properties = new ConviteProperties();
        properties.setValidade(Duration.ofDays(7));
        service = new ConviteService(repository, perfilService, properties, Clock.fixed(AGORA, ZoneOffset.UTC));

        consultorio = new Consultorio();
        consultorio.setId(5L);
        consultorio.setNome("Sorriso");
        consultorio.setCidade("Pouso Alegre");
        dentista = new Dentist();
        dentista.setId(90L);
        dentista.setNome("Dra. Ana");
        dentista.setConsultorio(consultorio);
        Login login = new Login();
        login.setId(LOGIN_DENTISTA);
        when(perfilService.buscar(LOGIN_DENTISTA)).thenReturn(new Perfil(login, null, dentista, List.of()));
    }

    private static String sha256(String texto) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8)));
    }

    private Convite convite(Instant expiraEm) {
        Convite c = new Convite();
        c.setConsultorio(consultorio);
        c.setCriadoPor(dentista);
        c.setCriadoEm(AGORA.minusSeconds(60));
        c.setExpiraEm(expiraEm);
        return c;
    }

    @Test
    void criaConviteDoConsultorioDoDentistaGuardandoSoOHashDoToken() throws Exception {
        ConviteCriadoResponse resposta = service.criar(LOGIN_DENTISTA);

        ArgumentCaptor<Convite> captor = ArgumentCaptor.forClass(Convite.class);
        verify(repository).save(captor.capture());
        Convite salvo = captor.getValue();
        assertThat(salvo.getConsultorio()).isSameAs(consultorio);
        assertThat(salvo.getCriadoPor()).isSameAs(dentista);
        assertThat(salvo.getExpiraEm()).isEqualTo(AGORA.plus(Duration.ofDays(7)));
        assertThat(salvo.getTokenHash()).isEqualTo(sha256(resposta.token())).hasSize(64);
        assertThat(salvo.getTokenHash()).isNotEqualTo(resposta.token());
        // 32 bytes aleatórios em base64url sem padding
        assertThat(resposta.token()).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(resposta.expiraEm()).isEqualTo(salvo.getExpiraEm());
    }

    @Test
    void cadaConviteTemUmTokenDiferente() {
        assertThat(service.criar(LOGIN_DENTISTA).token()).isNotEqualTo(service.criar(LOGIN_DENTISTA).token());
    }

    @Test
    void quemNaoEhDentistaNaoGerenciaConvites() {
        Login login = new Login();
        login.setId(7L);
        when(perfilService.buscar(7L)).thenReturn(new Perfil(login, new Patient(), null, List.of()));

        assertThatThrownBy(() -> service.criar(7L)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.listar(7L)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.excluir(7L, 1L)).isInstanceOf(AccessDeniedException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void conviteAtivoEhValidoEMostraSoNomeECidadeDoConsultorio() throws Exception {
        when(repository.findByTokenHash(sha256("tok"))).thenReturn(Optional.of(convite(AGORA.plusSeconds(60))));

        var info = service.consultar(" tok ");

        assertThat(info.nomeConsultorio()).isEqualTo("Sorriso");
        assertThat(info.cidade()).isEqualTo("Pouso Alegre");
    }

    @Test
    void conviteInexistenteVencidoOuUsadoTemTodosOMesmoErro() throws Exception {
        Convite vencido = convite(AGORA.minusSeconds(1));
        Convite usado = convite(AGORA.plusSeconds(60));
        java.lang.reflect.Field campo = Convite.class.getDeclaredField("usadoEm");
        campo.setAccessible(true);
        campo.set(usado, AGORA.minusSeconds(5));
        when(repository.findByTokenHash(sha256("vencido"))).thenReturn(Optional.of(vencido));
        when(repository.findByTokenHash(sha256("usado"))).thenReturn(Optional.of(usado));
        when(repository.findByTokenHash(sha256("nada"))).thenReturn(Optional.empty());

        for (String token : new String[]{"vencido", "usado", "nada", "", "   ", null}) {
            assertThatThrownBy(() -> service.buscarValido(token))
                    .isInstanceOf(ConviteInvalidoException.class)
                    .hasMessage("Convite inválido ou expirado.");
        }
    }

    @Test
    void consumirFalhaQuandoOUpdateAtomicoNaoAtingeNenhumaLinha() {
        Login novo = new Login();
        Convite convite = convite(AGORA.plusSeconds(60));
        when(repository.marcarUsado(any(), eq(novo), eq(AGORA))).thenReturn(0);

        assertThatThrownBy(() -> service.consumir(convite, novo)).isInstanceOf(ConviteInvalidoException.class);
    }

    @Test
    void consumirPassaSeOUpdateAtingiuUmaLinha() {
        Login novo = new Login();
        Convite convite = convite(AGORA.plusSeconds(60));
        when(repository.marcarUsado(any(), eq(novo), eq(AGORA))).thenReturn(1);

        service.consumir(convite, novo);

        verify(repository).marcarUsado(any(), eq(novo), eq(AGORA));
    }

    @Test
    void listaOsConvitesDoConsultorioComStatus() {
        Convite ativo = convite(AGORA.plusSeconds(60));
        Convite vencido = convite(AGORA.minusSeconds(60));
        Convite usado = convite(AGORA.plusSeconds(60));
        marcarUsado(usado);
        when(repository.findDoConsultorio(5L)).thenReturn(List.of(ativo, vencido, usado));

        List<ConviteResumoResponse> lista = service.listar(LOGIN_DENTISTA);

        assertThat(lista).extracting(ConviteResumoResponse::status)
                .containsExactly(Convite.Status.ATIVO, Convite.Status.EXPIRADO, Convite.Status.USADO);
        assertThat(lista.get(0).criadoPor()).isEqualTo("Dra. Ana");
    }

    @Test
    void excluiDeVezSoConvitesDoProprioConsultorio() {
        Convite convite = convite(AGORA.plusSeconds(60));
        Convite vencido = convite(AGORA.minusSeconds(60));
        when(repository.findByIdAndConsultorioId(1L, 5L)).thenReturn(Optional.of(convite));
        when(repository.findByIdAndConsultorioId(3L, 5L)).thenReturn(Optional.of(vencido));
        when(repository.findByIdAndConsultorioId(2L, 5L)).thenReturn(Optional.empty());

        service.excluir(LOGIN_DENTISTA, 1L);
        service.excluir(LOGIN_DENTISTA, 3L);

        verify(repository).delete(convite);
        verify(repository).delete(vencido);
        assertThatThrownBy(() -> service.excluir(LOGIN_DENTISTA, 2L)).isInstanceOf(ConviteInvalidoException.class);
    }

    @Test
    void conviteJaUsadoNaoEhExcluido() throws Exception {
        Convite usado = convite(AGORA.plusSeconds(60));
        marcarUsado(usado);
        when(repository.findByIdAndConsultorioId(1L, 5L)).thenReturn(Optional.of(usado));

        assertThatThrownBy(() -> service.excluir(LOGIN_DENTISTA, 1L)).isInstanceOf(ConviteInvalidoException.class);
        verify(repository, never()).delete(any(Convite.class));
    }

    private static void marcarUsado(Convite convite) {
        try {
            java.lang.reflect.Field campo = Convite.class.getDeclaredField("usadoEm");
            campo.setAccessible(true);
            campo.set(convite, AGORA.minusSeconds(5));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
