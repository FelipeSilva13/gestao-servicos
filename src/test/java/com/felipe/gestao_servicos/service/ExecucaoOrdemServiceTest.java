package com.felipe.gestao_servicos.service;

import com.felipe.gestao_servicos.domain.OrdemServico;
import com.felipe.gestao_servicos.domain.PausaServico;
import com.felipe.gestao_servicos.domain.Tenant;
import com.felipe.gestao_servicos.enums.MotivoPausa;
import com.felipe.gestao_servicos.repository.PausaServicoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExecucaoOrdemServiceTest {

    @Mock PausaServicoRepository pausaRepository;

    @Test
    void tempoTrabalhadoDescontaAsPausas() {
        LocalDateTime inicio = LocalDateTime.of(2026, 11, 27, 8, 0);
        OrdemServico os = new OrdemServico();
        os.setId(7L);
        Tenant tenant = new Tenant();
        tenant.setId(1L);
        os.setTenant(tenant);
        os.setDataInicio(inicio);
        os.setDataFim(inicio.plusHours(5));
        when(pausaRepository.findByOrdemIdAndTenantIdOrderByInicioAsc(7L, 1L)).thenReturn(List.of(
                pausa(MotivoPausa.AGUARDANDO_MATERIAL, inicio.plusMinutes(60), inicio.plusMinutes(90)),
                pausa(MotivoPausa.REFEICAO, inicio.plusHours(3), inicio.plusHours(4))));

        ExecucaoOrdemService.Resumo resumo = new ExecucaoOrdemService(pausaRepository).resumo(os);

        assertEquals(Duration.ofMinutes(210), resumo.trabalhado());
        assertEquals("3h 30min", resumo.getTrabalhadoFormatado());
        assertEquals("1h 30min", resumo.getPausadoFormatado());
        assertNull(resumo.pausaAtual());
    }

    @Test
    void formataMinutos() {
        assertEquals("0 min", ExecucaoOrdemService.formatar(Duration.ofSeconds(40)));
        assertEquals("45 min", ExecucaoOrdemService.formatar(Duration.ofMinutes(45)));
        assertEquals("2h 05min", ExecucaoOrdemService.formatar(Duration.ofMinutes(125)));
    }

    private static PausaServico pausa(MotivoPausa motivo, LocalDateTime inicio, LocalDateTime fim) {
        PausaServico p = new PausaServico();
        p.setMotivo(motivo);
        p.setInicio(inicio);
        p.setFim(fim);
        return p;
    }
}
