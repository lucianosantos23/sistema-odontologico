package com.sistema.odontologico.cadastro.service;

import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.autenticacao.repository.AuthenticationRepository;
import com.sistema.odontologico.cadastro.dtos.RegistrationRequest;
import com.sistema.odontologico.cadastro.dtos.RegistrationResponse;
import com.sistema.odontologico.cadastro.dtos.TipoUsuario;
import com.sistema.odontologico.cadastro.exception.ConsultorioAlreadyExistsException;
import com.sistema.odontologico.cadastro.exception.EmailAlreadyRegisteredException;
import com.sistema.odontologico.config.CamposInvalidosException;
import com.sistema.odontologico.convite.entity.Convite;
import com.sistema.odontologico.convite.exception.ConviteInvalidoException;
import com.sistema.odontologico.convite.service.ConviteService;
import com.sistema.odontologico.consultorio.config.CidadesProperties;
import com.sistema.odontologico.consultorio.entity.Consultorio;
import com.sistema.odontologico.consultorio.repository.ConsultorioRepository;
import com.sistema.odontologico.dentista.entity.Dentist;
import com.sistema.odontologico.dentista.repository.DentistRepository;
import com.sistema.odontologico.paciente.entity.EmailNormalizer;
import com.sistema.odontologico.paciente.entity.Patient;
import com.sistema.odontologico.paciente.entity.Role;
import com.sistema.odontologico.paciente.repository.PatientRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class PatientRegistrationService implements RegistrationService {

    private final AuthenticationRepository logins;
    private final PatientRepository pacientes;
    private final DentistRepository dentistas;
    private final ConsultorioRepository consultorios;
    private final CidadesProperties cidades;
    private final ConviteService convites;
    private final PasswordEncoder passwordEncoder;

    public PatientRegistrationService(
            AuthenticationRepository logins,
            PatientRepository pacientes,
            DentistRepository dentistas,
            ConsultorioRepository consultorios,
            CidadesProperties cidades,
            ConviteService convites,
            PasswordEncoder passwordEncoder) {
        this.logins = logins;
        this.pacientes = pacientes;
        this.dentistas = dentistas;
        this.consultorios = consultorios;
        this.cidades = cidades;
        this.convites = convites;
        this.passwordEncoder = passwordEncoder;
    }

    // TODO: sem convite, o cadastro de dentista continua aberto: qualquer pessoa cria um consultório e passa a
    //  ver os nomes dos pacientes dele. Antes de abrir ao público, validar o CRO por uma API externa.
    // Transacional: login, consultório e perfil são gravados juntos ou nenhum deles
    @Override
    @Transactional
    public RegistrationResponse cadastrar(RegistrationRequest dados) {
        // O tipo vem do cadastro público; ADMIN não existe em TipoUsuario e nunca é aceito aqui
        boolean dentista = dados.tipoUsuario() == TipoUsuario.DENTISTA;

        String cidade = null;
        Convite convite = null;
        if (dentista && temConvite(dados)) {
            convite = buscarConvite(dados.conviteToken());
        } else if (dentista) {
            cidade = validarDentista(dados);
        } else if (dados.consultorioId() == null) {
            throw new CamposInvalidosException("consultorioId", "Selecione o consultório.");
        }

        String email = EmailNormalizer.normalizar(dados.email());
        if (logins.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException(email);
        }

        return dentista ? cadastrarDentista(dados, email, cidade, convite) : cadastrarPaciente(dados, email);
    }

    private boolean temConvite(RegistrationRequest dados) {
        return dados.conviteToken() != null && !dados.conviteToken().isBlank();
    }

    private Convite buscarConvite(String token) {
        try {
            return convites.buscarValido(token);
        } catch (ConviteInvalidoException ex) {
            throw new CamposInvalidosException("conviteToken", ex.getMessage());
        }
    }

    /** Devolve a cidade oficial; falha com um erro por campo se cidade ou nome do consultório não servem. */
    private String validarDentista(RegistrationRequest dados) {
        Map<String, String> erros = new LinkedHashMap<>();
        String cidade = cidades.canonica(dados.cidade()).orElse(null);
        if (cidade == null) {
            erros.put("cidade", "Selecione uma cidade válida.");
        }
        if (dados.nomeConsultorio() == null || dados.nomeConsultorio().isBlank()) {
            erros.put("nomeConsultorio", "Informe o nome do consultório.");
        }
        if (!erros.isEmpty()) {
            throw new CamposInvalidosException(erros);
        }
        return cidade;
    }

    private RegistrationResponse cadastrarDentista(RegistrationRequest dados, String email, String cidade, Convite convite) {
        Consultorio consultorio = convite != null ? convite.getConsultorio() : novoConsultorio(dados, cidade);
        Login login = salvarLogin(novoLogin(dados, email, Role.DENTISTA));

        if (convite != null) {
            // Atômico: se outra requisição usou o link no meio do caminho, a transação inteira é desfeita
            try {
                convites.consumir(convite, login);
            } catch (ConviteInvalidoException ex) {
                throw new CamposInvalidosException("conviteToken", ex.getMessage());
            }
        } else {
            try {
                consultorios.saveAndFlush(consultorio);
            } catch (DataIntegrityViolationException ex) {
                // Outro cadastro criou o mesmo consultório entre a verificação e a gravação
                throw new ConsultorioAlreadyExistsException();
            }
        }

        Dentist dentista = new Dentist();
        dentista.setNome(dados.name());
        dentista.setLogin(login);
        dentista.setConsultorio(consultorio);
        dentistas.save(dentista);

        return RegistrationResponse.from(login, dentista.getNome());
    }

    private Consultorio novoConsultorio(RegistrationRequest dados, String cidade) {
        Consultorio consultorio = new Consultorio();
        consultorio.setNome(dados.nomeConsultorio());
        consultorio.setCidade(cidade);
        if (consultorios.existsByCidadeAndChaveNome(cidade, consultorio.getChaveNome())) {
            throw new ConsultorioAlreadyExistsException();
        }
        return consultorio;
    }

    private RegistrationResponse cadastrarPaciente(RegistrationRequest dados, String email) {
        Consultorio consultorio = consultorios.findById(dados.consultorioId())
                .orElseThrow(() -> new CamposInvalidosException("consultorioId", "Consultório não encontrado."));

        Login login = salvarLogin(novoLogin(dados, email, Role.PACIENTE));

        Patient paciente = new Patient();
        paciente.setNome(dados.name());
        paciente.setLogin(login);
        paciente.setConsultorio(consultorio);
        pacientes.save(paciente);

        return RegistrationResponse.from(login, paciente.getNome());
    }

    private Login novoLogin(RegistrationRequest dados, String email, Role role) {
        Login login = new Login();
        login.setEmail(email);
        login.setPassword(passwordEncoder.encode(dados.password()));
        login.setRole(role);
        return login;
    }

    // A restrição única no banco cobre cadastros simultâneos que passem pela verificação acima
    private Login salvarLogin(Login login) {
        try {
            return logins.saveAndFlush(login);
        } catch (DataIntegrityViolationException ex) {
            throw new EmailAlreadyRegisteredException(login.getEmail());
        }
    }
}
