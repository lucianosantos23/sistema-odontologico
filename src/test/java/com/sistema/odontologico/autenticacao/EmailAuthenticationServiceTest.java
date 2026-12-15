package com.sistema.odontologico.autenticacao;

import com.sistema.odontologico.autenticacao.dtos.AuthenticationRequest;
import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.autenticacao.repository.AuthenticationRepository;
import com.sistema.odontologico.autenticacao.service.EmailAuthenticationService;
import com.sistema.odontologico.paciente.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EmailAuthenticationServiceTest {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final AuthenticationRepository repository = mock(AuthenticationRepository.class);
    private final EmailAuthenticationService service = new EmailAuthenticationService(repository, encoder);

    private Login conta(boolean ativo) {
        Login login = new Login();
        login.setId(1L);
        login.setRole(Role.PACIENTE);
        login.setEmail("maria@email.com");
        login.setPassword(encoder.encode("senhaSegura123"));
        login.setAtivo(ativo);
        when(repository.findByEmail("maria@email.com")).thenReturn(Optional.of(login));
        return login;
    }

    @Test
    void aceitaSenhaCorretaNormalizandoOEmail() {
        Login login = conta(true);

        assertThat(service.autenticar(new AuthenticationRequest(" Maria@Email.com ", "senhaSegura123"))).contains(login);
    }

    @Test
    void recusaSenhaErradaEEmailInexistente() {
        conta(true);

        assertThat(service.autenticar(new AuthenticationRequest("maria@email.com", "errada"))).isEmpty();
        assertThat(service.autenticar(new AuthenticationRequest("ninguem@email.com", "senhaSegura123"))).isEmpty();
    }

    @Test
    void recusaContaInativaMesmoComSenhaCorreta() {
        conta(false);

        assertThat(service.autenticar(new AuthenticationRequest("maria@email.com", "senhaSegura123"))).isEmpty();
    }
}
