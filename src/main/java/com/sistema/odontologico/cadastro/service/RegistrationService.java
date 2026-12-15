package com.sistema.odontologico.cadastro.service;

import com.sistema.odontologico.cadastro.dtos.RegistrationRequest;
import com.sistema.odontologico.cadastro.dtos.RegistrationResponse;

public interface RegistrationService {
    RegistrationResponse cadastrar(RegistrationRequest dados);
}
