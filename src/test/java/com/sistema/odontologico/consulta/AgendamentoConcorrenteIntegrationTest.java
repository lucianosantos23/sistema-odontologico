package com.sistema.odontologico.consulta;

import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.autenticacao.repository.AuthenticationRepository;
import com.sistema.odontologico.consulta.dtos.ConsultaRequest;
import com.sistema.odontologico.consulta.entity.Consulta;
import com.sistema.odontologico.consulta.exception.HorarioIndisponivelException;
import com.sistema.odontologico.consulta.repository.ConsultaRepository;
import com.sistema.odontologico.consulta.service.ConsultaService;
import com.sistema.odontologico.consultorio.entity.Consultorio;
import com.sistema.odontologico.consultorio.repository.ConsultorioRepository;
import com.sistema.odontologico.dentista.entity.Dentist;
import com.sistema.odontologico.dentista.repository.DentistRepository;
import com.sistema.odontologico.paciente.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Duas criações simultâneas e sobrepostas na mesma agenda: a trava da linha do dentista deve deixar só uma passar.
 * Sem @Transactional no teste, para as threads verem o que a outra gravou; os dados são apagados ao final.
 */
@SpringBootTest
class AgendamentoConcorrenteIntegrationTest {

    // Segunda-feira dentro do expediente e fora da lista de feriados
    private static final LocalDateTime HORARIO = LocalDateTime.of(2030, 1, 14, 10, 0);

    @Autowired
    private ConsultaService service;

    @Autowired
    private ConsultaRepository consultas;

    @Autowired
    private AuthenticationRepository logins;

    @Autowired
    private DentistRepository dentistas;

    @Autowired
    private ConsultorioRepository consultorios;

    @Test
    void duasCriacoesSobrepostasSimultaneasSoUmaPassa() throws Exception {
        Consultorio consultorio = new Consultorio();
        consultorio.setNome("Clinica " + UUID.randomUUID());
        consultorio.setCidade("Pouso Alegre");
        consultorios.saveAndFlush(consultorio);

        Login login = new Login();
        login.setEmail(UUID.randomUUID() + "@teste.com");
        login.setPassword("hash");
        login.setRole(Role.DENTISTA);
        logins.saveAndFlush(login);

        Dentist dentista = new Dentist();
        dentista.setNome("Dra. Concorrente");
        dentista.setLogin(login);
        dentista.setConsultorio(consultorio);
        dentistas.saveAndFlush(dentista);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch largada = new CountDownLatch(1);
            List<Callable<Boolean>> tarefas = new ArrayList<>();
            // 10:00–10:40 (canal) e 10:20–10:40 (avaliação) se sobrepõem, mas começam em horários diferentes:
            // a constraint única sozinha não impediria
            for (LocalDateTime inicio : List.of(HORARIO, HORARIO.plusMinutes(20))) {
                String tipo = inicio.equals(HORARIO) ? "CANAL" : "AVALIACAO";
                tarefas.add(() -> {
                    largada.await();
                    try {
                        service.criar(login.getId(), new ConsultaRequest(inicio, tipo, null, "Paciente " + tipo));
                        return true;
                    } catch (HorarioIndisponivelException e) {
                        return false;
                    }
                });
            }
            List<Future<Boolean>> resultados = new ArrayList<>();
            tarefas.forEach(t -> resultados.add(pool.submit(t)));
            largada.countDown();

            long sucessos = 0;
            for (Future<Boolean> f : resultados) {
                if (f.get()) {
                    sucessos++;
                }
            }
            assertThat(sucessos).isEqualTo(1);
        } finally {
            pool.shutdownNow();
            List<Consulta> criadas = consultas.findDaAgendaBetween(
                    dentista.getId(), HORARIO.toLocalDate().atStartOfDay(), HORARIO.toLocalDate().plusDays(1).atStartOfDay());
            consultas.deleteAll(criadas);
            dentistas.delete(dentista);
            logins.delete(login);
            consultorios.delete(consultorio);
        }
    }
}
