package com.sistema.odontologico.consulta.exception;

public class HorarioIndisponivelException extends RuntimeException {

    public HorarioIndisponivelException() {
        super("Já existe uma consulta agendada neste horário. Escolha outro horário.");
    }

    private HorarioIndisponivelException(String mensagem) {
        super(mensagem);
    }

    /** O início está livre, mas o procedimento invade a consulta seguinte. */
    public static HorarioIndisponivelException naoCabe() {
        return new HorarioIndisponivelException(
                "O procedimento não cabe neste horário: ele invade a próxima consulta. Escolha outro horário ou procedimento.");
    }
}
