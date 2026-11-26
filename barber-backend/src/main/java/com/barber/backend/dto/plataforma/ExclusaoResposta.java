package com.barber.backend.dto.plataforma;

import java.time.Instant;

/**
 * excluida = true: foi apagada na hora (barbearia de teste, sem domínio próprio).
 * excluida = false: ficou agendada para "agendadaPara" (com domínio próprio: 7 dias).
 */
public record ExclusaoResposta(boolean excluida, Instant agendadaPara) {
}
