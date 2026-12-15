package com.sistema.odontologico.cadastro;

import com.jayway.jsonpath.JsonPath;
import com.sistema.odontologico.autenticacao.dtos.AuthenticationRequest;
import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.autenticacao.repository.AuthenticationRepository;
import com.sistema.odontologico.autenticacao.service.AuthenticationService;
import com.sistema.odontologico.consultorio.entity.Consultorio;
import com.sistema.odontologico.consultorio.repository.ConsultorioRepository;
import com.sistema.odontologico.dentista.repository.DentistRepository;
import com.sistema.odontologico.paciente.entity.Role;
import com.sistema.odontologico.paciente.repository.PatientRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Usa o banco do .env; cada teste é revertido ao final (@Transactional). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RegistrationIntegrationTest {

    private static final String SENHA = "senhaSegura123";
    private static final String CIDADE = "Pouso Alegre";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthenticationRepository logins;

    @Autowired
    private PatientRepository pacientes;

    @Autowired
    private DentistRepository dentistas;

    @Autowired
    private ConsultorioRepository consultorios;

    @Autowired
    private com.sistema.odontologico.convite.repository.ConviteRepository conviteRepository;

    @Autowired
    private AuthenticationService authenticationService;

    // ---------- login e /me (comportamento inalterado para o usuário) ----------

    @Test
    void pacienteCadastradoAutenticaPeloServicoEPelaApi() throws Exception {
        Long consultorioId = novoConsultorio();
        String email = emailUnico();
        cadastrarPaciente(email, consultorioId).andExpect(status().isCreated())
                .andExpect(jsonPath("$.password").doesNotExist());

        Login salvo = logins.findByEmail(email).orElseThrow();
        assertThat(salvo.getPassword()).isNotEqualTo(SENHA).startsWith("$2");
        assertThat(salvo.getRole()).isEqualTo(Role.PACIENTE);
        assertThat(salvo.isAtivo()).isTrue();
        assertThat(salvo.getCriadoEm()).isNotNull();
        assertThat(authenticationService.autenticar(new AuthenticationRequest(email, SENHA))).isPresent();
        assertThat(authenticationService.autenticar(new AuthenticationRequest(email, "senhaErrada"))).isEmpty();

        login(email, SENHA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(1800));
        login(email, "senhaErrada")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("E-mail ou senha inválidos."));
        login("naoexiste-" + email, SENHA).andExpect(status().isUnauthorized());
    }

    @Test
    void contaDesativadaNaoConsegueEntrar() throws Exception {
        String email = emailUnico();
        cadastrarPaciente(email, novoConsultorio()).andExpect(status().isCreated());
        Login login = logins.findByEmail(email).orElseThrow();
        login.setAtivo(false);
        logins.saveAndFlush(login);

        login(email, SENHA).andExpect(status().isUnauthorized());
    }

    @Test
    void loginNaoDeveDistinguirCaixaDoEmail() throws Exception {
        String email = emailUnico();
        cadastrarPaciente(email.toUpperCase(), novoConsultorio()).andExpect(status().isCreated());

        login(email, SENHA).andExpect(status().isOk());
        cadastrarPaciente(email, novoConsultorio()).andExpect(status().isConflict());
    }

    @Test
    void meDevolveONomeDoPerfilEARole() throws Exception {
        String email = emailUnico();
        cadastrarPaciente(email, novoConsultorio()).andExpect(status().isCreated());
        String token = tokenDe(email);

        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token + "x"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(logins.findByEmail(email).orElseThrow().getId()))
                .andExpect(jsonPath("$.name").value("Usuario Teste"))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("PACIENTE"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void loginComCorpoInvalidoDeveRetornar400() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    // ---------- cadastro ----------

    @Test
    void cadastroDeDentistaCriaLoginConsultorioEDentistJuntosEPermiteAAgenda() throws Exception {
        String email = emailUnico();
        String nomeConsultorio = "Clinica " + UUID.randomUUID();
        long antes = dentistas.count();

        cadastrarDentista(email, nomeConsultorio).andExpect(status().isCreated());

        Login login = logins.findByEmail(email).orElseThrow();
        assertThat(login.getRole()).isEqualTo(Role.DENTISTA);
        assertThat(dentistas.count()).isEqualTo(antes + 1);
        var dentista = dentistas.findByLoginId(login.getId()).orElseThrow();
        assertThat(dentista.getConsultorio().getNome()).isEqualTo(nomeConsultorio);
        assertThat(dentista.getConsultorio().getCidade()).isEqualTo(CIDADE);
        assertThat(pacientes.findByLoginId(login.getId())).isEmpty();

        mockMvc.perform(get("/api/consultas/agenda").param("data", "2030-01-07")
                        .header("Authorization", "Bearer " + tokenDe(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fechado").value(false))
                .andExpect(jsonPath("$.itens[0].hora").value("08:00"));
    }

    @Test
    void conviteDeUsoUnicoLevaOSegundoDentistaAoMesmoConsultorio() throws Exception {
        String emailA = emailUnico();
        cadastrarDentista(emailA, "Clinica " + UUID.randomUUID()).andExpect(status().isCreated());
        String tokenA = tokenDe(emailA);

        String resposta = mockMvc.perform(post("/api/convites").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String convite = JsonPath.read(resposta, "$.token");
        Long conviteId = ((Number) JsonPath.read(resposta, "$.id")).longValue();

        mockMvc.perform(get("/api/convites/publico/" + convite))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cidade").value(CIDADE));

        String emailB = emailUnico();
        cadastrar("""
                {"name":"Dr. Bruno","email":"%s","password":"%s","tipoUsuario":"DENTISTA","conviteToken":"%s"}
                """.formatted(emailB, SENHA, convite)).andExpect(status().isCreated());

        Long consultorioA = dentistas.findByLoginId(logins.findByEmail(emailA).orElseThrow().getId())
                .orElseThrow().getConsultorio().getId();
        Long consultorioB = dentistas.findByLoginId(logins.findByEmail(emailB).orElseThrow().getId())
                .orElseThrow().getConsultorio().getId();
        assertThat(consultorioB).isEqualTo(consultorioA);
        assertThat(logins.findByEmail(emailB).orElseThrow().getRole()).isEqualTo(Role.DENTISTA);

        // Uso único: o mesmo link não serve de novo, e a consulta pública passa a dar 404
        cadastrar("""
                {"name":"Dr. Carlos","email":"%s","password":"%s","tipoUsuario":"DENTISTA","conviteToken":"%s"}
                """.formatted(emailUnico(), SENHA, convite))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.conviteToken").exists());
        mockMvc.perform(get("/api/convites/publico/" + convite)).andExpect(status().isNotFound());
        assertThat(conviteId).isNotNull();
    }

    @Test
    void conviteExcluidoSomeDoBancoEOLinkDeixaDeValer() throws Exception {
        String emailA = emailUnico();
        cadastrarDentista(emailA, "Clinica " + UUID.randomUUID()).andExpect(status().isCreated());
        String tokenA = tokenDe(emailA);
        String resposta = mockMvc.perform(post("/api/convites").header("Authorization", "Bearer " + tokenA))
                .andReturn().getResponse().getContentAsString();
        String convite = JsonPath.read(resposta, "$.token");
        Number id = JsonPath.read(resposta, "$.id");

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/convites/" + id)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNoContent());

        assertThat(conviteRepository.existsById(id.longValue())).isFalse();
        mockMvc.perform(get("/api/convites")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/convites/publico/" + convite)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/convites/publico/token-que-nao-existe")).andExpect(status().isNotFound());
    }

    @Test
    void pacienteNaoGerenciaConvites() throws Exception {
        String email = emailUnico();
        cadastrarPaciente(email, novoConsultorio()).andExpect(status().isCreated());

        mockMvc.perform(post("/api/convites").header("Authorization", "Bearer " + tokenDe(email)))
                .andExpect(status().isForbidden());
    }

    @Test
    void consultorioComMesmoNomeNormalizadoNaMesmaCidadeRetorna409NoCampo() throws Exception {
        String nome = "Clinica " + UUID.randomUUID();
        cadastrarDentista(emailUnico(), nome).andExpect(status().isCreated());
        long logins0 = logins.count();

        cadastrarDentista(emailUnico(), "  " + nome.toUpperCase().replace(" ", "   ") + " ")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.nomeConsultorio").exists());
        assertThat(logins.count()).isEqualTo(logins0);
    }

    @Test
    void dentistaComCidadeForaDaListaOuSemConsultorioRecebe400PorCampo() throws Exception {
        mockMvc.perform(post("/api/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Ana","email":"%s","password":"%s","tipoUsuario":"DENTISTA","cidade":"Atlantida"}
                        """.formatted(emailUnico(), SENHA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.cidade").exists())
                .andExpect(jsonPath("$.errors.nomeConsultorio").exists());
    }

    @Test
    void pacienteComConsultorioAusenteOuInexistenteRecebe400NoCampo() throws Exception {
        mockMvc.perform(post("/api/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Maria","email":"%s","password":"%s","tipoUsuario":"PACIENTE"}
                        """.formatted(emailUnico(), SENHA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.consultorioId").exists());
        cadastrarPaciente(emailUnico(), 999_999_999L)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.consultorioId").exists());
    }

    @Test
    void cadastroNaoAceitaAdminNemTipoAusente() throws Exception {
        for (String tipo : new String[]{"\"tipoUsuario\":\"ADMIN\",", ""}) {
            mockMvc.perform(post("/api/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                            {"name":"X","email":"%s","password":"%s",%s"consultorioId":1}
                            """.formatted(emailUnico(), SENHA, tipo)))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void naoDevePermitirEmailDuplicado() throws Exception {
        String email = emailUnico();
        Long consultorioId = novoConsultorio();

        cadastrarPaciente(email, consultorioId).andExpect(status().isCreated());
        cadastrarPaciente(email, consultorioId).andExpect(status().isConflict());
    }

    @Test
    void bancoDeveGarantirUnicidadeDoEmail() {
        String email = emailUnico();
        logins.saveAndFlush(novoLogin(email));

        assertThatThrownBy(() -> logins.saveAndFlush(novoLogin(email)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void bancoDeveGarantirUnicidadeDoNomeDoConsultorioPorCidade() {
        String nome = "Unico " + UUID.randomUUID();
        consultorios.saveAndFlush(consultorio(nome, CIDADE));
        consultorios.saveAndFlush(consultorio(nome, "Outra Cidade")); // outra cidade pode repetir o nome

        assertThatThrownBy(() -> consultorios.saveAndFlush(consultorio(nome.toUpperCase(), CIDADE)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void bancoPermiteMaisDeUmDentistaPorConsultorioMesmoEmBancoCriadoPelaVersaoAnterior() {
        // A limpeza de esquema legado remove uk_dentist_consultorio ao subir, mesmo que ela exista no banco
        Long consultorio = novoConsultorio();
        for (int i = 0; i < 2; i++) {
            Login login = logins.saveAndFlush(novoLogin(emailUnico()));
            var d = new com.sistema.odontologico.dentista.entity.Dentist();
            d.setNome("Dentista " + i);
            d.setLogin(login);
            d.setConsultorio(consultorios.getReferenceById(consultorio));
            dentistas.saveAndFlush(d);
        }
        assertThat(dentistas.findByConsultorioIdOrderByNomeAscIdAsc(consultorio)).hasSize(2);
    }

    // ---------- /api/cidades e /api/consultorios (públicos) ----------

    @Test
    void listaCidadesSemToken() throws Exception {
        mockMvc.perform(get("/api/cidades"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value(CIDADE));
    }

    @Test
    void buscaFiltraPorCidadeEPorNomeParcialSemDiferenciarCaixa() throws Exception {
        String marca = UUID.randomUUID().toString().substring(0, 8);
        consultorios.saveAndFlush(consultorio("Sorriso " + marca, CIDADE));
        consultorios.saveAndFlush(consultorio("Dente Feliz " + marca, CIDADE));
        consultorios.saveAndFlush(consultorio("Sorriso " + marca, "Outra Cidade"));

        String json = mockMvc.perform(get("/api/consultorios").param("cidade", CIDADE).param("busca", "SORRISO " + marca.toUpperCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens.length()").value(1))
                .andExpect(jsonPath("$.itens[0].cidade").value(CIDADE))
                .andExpect(jsonPath("$.itens[0].dentista").doesNotExist())
                .andExpect(jsonPath("$.temMais").value(false))
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<String>read(json, "$.itens[0].nome")).isEqualTo("Sorriso " + marca);
    }

    @Test
    void buscaPaginaOrdenaPorNomeELimitaOTamanho() throws Exception {
        String marca = UUID.randomUUID().toString().substring(0, 8);
        for (String letra : new String[]{"C", "A", "B"}) {
            consultorios.saveAndFlush(consultorio(letra + " " + marca, CIDADE));
        }

        mockMvc.perform(get("/api/consultorios").param("cidade", CIDADE).param("busca", marca).param("tamanho", "2"))
                .andExpect(jsonPath("$.itens.length()").value(2))
                .andExpect(jsonPath("$.itens[0].nome").value("A " + marca))
                .andExpect(jsonPath("$.itens[1].nome").value("B " + marca))
                .andExpect(jsonPath("$.temMais").value(true));
        mockMvc.perform(get("/api/consultorios").param("cidade", CIDADE).param("busca", marca)
                        .param("tamanho", "2").param("pagina", "1"))
                .andExpect(jsonPath("$.itens.length()").value(1))
                .andExpect(jsonPath("$.itens[0].nome").value("C " + marca))
                .andExpect(jsonPath("$.temMais").value(false));
        mockMvc.perform(get("/api/consultorios").param("cidade", CIDADE).param("tamanho", "9999"))
                .andExpect(status().isOk());
    }

    @Test
    void buscaTrataCuringasComoTextoLiteral() throws Exception {
        String marca = UUID.randomUUID().toString().substring(0, 8);
        consultorios.saveAndFlush(consultorio("Cem% " + marca, CIDADE));
        consultorios.saveAndFlush(consultorio("Cemx " + marca, CIDADE));

        mockMvc.perform(get("/api/consultorios").param("cidade", CIDADE).param("busca", "Cem% " + marca))
                .andExpect(jsonPath("$.itens.length()").value(1));
        mockMvc.perform(get("/api/consultorios").param("cidade", CIDADE).param("busca", "%"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/consultorios").param("cidade", CIDADE).param("busca", "Cem_ " + marca))
                .andExpect(jsonPath("$.itens.length()").value(0));
        mockMvc.perform(get("/api/consultorios").param("cidade", CIDADE).param("busca", "\\"))
                .andExpect(status().isOk());
    }

    @Test
    void buscaComParametrosInvalidosRetorna400() throws Exception {
        mockMvc.perform(get("/api/consultorios")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/consultorios").param("cidade", "Atlantida")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/consultorios").param("cidade", CIDADE).param("pagina", "-1"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/consultorios").param("cidade", CIDADE).param("tamanho", "0"))
                .andExpect(status().isBadRequest());
    }

    // ---------- apoio ----------

    private ResultActions cadastrar(String json) throws Exception {
        return mockMvc.perform(post("/api/cadastro").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions cadastrarDentista(String email, String nomeConsultorio) throws Exception {
        return cadastrar("""
                {"name":"Usuario Teste","email":"%s","password":"%s","tipoUsuario":"DENTISTA","cidade":"%s","nomeConsultorio":"%s"}
                """.formatted(email, SENHA, CIDADE, nomeConsultorio));
    }

    private ResultActions cadastrarPaciente(String email, Long consultorioId) throws Exception {
        return cadastrar("""
                {"name":"Usuario Teste","email":"%s","password":"%s","tipoUsuario":"PACIENTE","consultorioId":%d}
                """.formatted(email, SENHA, consultorioId));
    }

    private ResultActions login(String email, String senha) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(email, senha)));
    }

    private String tokenDe(String email) throws Exception {
        return JsonPath.read(login(email, SENHA).andReturn().getResponse().getContentAsString(), "$.accessToken");
    }

    private Long novoConsultorio() {
        return consultorios.saveAndFlush(consultorio("Clinica " + UUID.randomUUID(), CIDADE)).getId();
    }

    private static Consultorio consultorio(String nome, String cidade) {
        Consultorio c = new Consultorio();
        c.setNome(nome);
        c.setCidade(cidade);
        return c;
    }

    private static Login novoLogin(String email) {
        Login login = new Login();
        login.setEmail(email);
        login.setPassword("hash");
        return login;
    }

    private static String emailUnico() {
        return "teste-" + UUID.randomUUID() + "@email.com";
    }
}
