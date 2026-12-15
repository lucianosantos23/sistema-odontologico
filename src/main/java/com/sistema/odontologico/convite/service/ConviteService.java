package com.sistema.odontologico.convite.service;

import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.autenticacao.service.PerfilService;
import com.sistema.odontologico.convite.config.ConviteProperties;
import com.sistema.odontologico.convite.dtos.ConviteDtos.ConviteCriadoResponse;
import com.sistema.odontologico.convite.dtos.ConviteDtos.ConviteInfoResponse;
import com.sistema.odontologico.convite.dtos.ConviteDtos.ConviteResumoResponse;
import com.sistema.odontologico.convite.entity.Convite;
import com.sistema.odontologico.convite.exception.ConviteInvalidoException;
import com.sistema.odontologico.convite.repository.ConviteRepository;
import com.sistema.odontologico.dentista.entity.Dentist;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/** Convites por link para um dentista entrar em um consultório existente. */
@Service
public class ConviteService {

    private static final int BYTES_DO_TOKEN = 32;

    private final SecureRandom random = new SecureRandom();
    private final ConviteRepository repository;
    private final PerfilService perfilService;
    private final ConviteProperties properties;
    private final Clock clock;

    public ConviteService(ConviteRepository repository, PerfilService perfilService,
                          ConviteProperties properties, Clock clock) {
        this.repository = repository;
        this.perfilService = perfilService;
        this.properties = properties;
        this.clock = clock;
    }

    /** Qualquer dentista do consultório pode convidar; o consultório é sempre o dele. */
    @Transactional
    public ConviteCriadoResponse criar(Long loginId) {
        Dentist dentista = dentistaDe(loginId);

        byte[] bruto = new byte[BYTES_DO_TOKEN];
        random.nextBytes(bruto);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bruto);

        Instant agora = Instant.now(clock);
        Convite convite = new Convite();
        convite.setTokenHash(hash(token));
        convite.setConsultorio(dentista.getConsultorio());
        convite.setCriadoPor(dentista);
        convite.setCriadoEm(agora);
        convite.setExpiraEm(agora.plus(properties.getValidade()));
        repository.save(convite);

        return new ConviteCriadoResponse(convite.getId(), token, convite.getExpiraEm());
    }

    @Transactional(readOnly = true)
    public List<ConviteResumoResponse> listar(Long loginId) {
        Dentist dentista = dentistaDe(loginId);
        Instant agora = Instant.now(clock);
        return repository.findDoConsultorio(dentista.getConsultorio().getId()).stream()
                .map(c -> new ConviteResumoResponse(
                        c.getId(), c.getCriadoEm(), c.getExpiraEm(), c.status(agora), c.getCriadoPor().getNome()))
                .toList();
    }

    /**
     * Apaga o convite de vez (o link deixa de existir). Só convites do próprio consultório são encontrados; os
     * já usados ficam, como registro de quem entrou por eles.
     */
    @Transactional
    public void excluir(Long loginId, Long conviteId) {
        Dentist dentista = dentistaDe(loginId);
        Convite convite = repository.findByIdAndConsultorioId(conviteId, dentista.getConsultorio().getId())
                .orElseThrow(ConviteInvalidoException::new);
        if (convite.getUsadoEm() != null) {
            throw new ConviteInvalidoException();
        }
        repository.delete(convite);
    }

    /** O que a página do convite mostra (público): só nome e cidade do consultório. */
    @Transactional(readOnly = true)
    public ConviteInfoResponse consultar(String token) {
        Convite convite = buscarValido(token);
        return new ConviteInfoResponse(convite.getConsultorio().getNome(), convite.getConsultorio().getCidade());
    }

    /** Convite que existe, não foi usado e não venceu; senão, sempre o mesmo erro genérico. */
    @Transactional(readOnly = true)
    public Convite buscarValido(String token) {
        if (token == null || token.isBlank()) {
            throw new ConviteInvalidoException();
        }
        return repository.findByTokenHash(hash(token.trim()))
                .filter(c -> c.status(Instant.now(clock)) == Convite.Status.ATIVO)
                .orElseThrow(ConviteInvalidoException::new);
    }

    /** Consome o convite para o login recém-criado; falha se alguém o usou/excluiu no meio do caminho. */
    @Transactional
    public void consumir(Convite convite, Login login) {
        if (repository.marcarUsado(convite.getId(), login, Instant.now(clock)) == 0) {
            throw new ConviteInvalidoException();
        }
    }

    private Dentist dentistaDe(Long loginId) {
        Dentist dentista = perfilService.buscar(loginId).dentista();
        if (dentista == null) {
            throw new AccessDeniedException("Apenas dentistas gerenciam convites.");
        }
        return dentista;
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
