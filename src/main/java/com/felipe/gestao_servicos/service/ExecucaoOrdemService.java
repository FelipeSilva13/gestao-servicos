package com.felipe.gestao_servicos.service;

import com.felipe.gestao_servicos.domain.OrdemServico;
import com.felipe.gestao_servicos.domain.PausaServico;
import com.felipe.gestao_servicos.repository.PausaServicoRepository;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/** Pausas e tempo efetivo de trabalho na execução de uma ordem de serviço. */
@Service
public class ExecucaoOrdemService {

    private final PausaServicoRepository pausaRepository;

    public ExecucaoOrdemService(PausaServicoRepository pausaRepository) {
        this.pausaRepository = pausaRepository;
    }

    /** Situação da execução para exibição: pausas registradas e tempos acumulados. */
    public record Resumo(List<PausaServico> pausas, PausaServico pausaAtual, Duration trabalhado, Duration pausado) {
        public String getTrabalhadoFormatado() {
            return formatar(trabalhado);
        }

        public String getPausadoFormatado() {
            return formatar(pausado);
        }
    }

    public Resumo resumo(OrdemServico os) {
        List<PausaServico> pausas = pausas(os);
        LocalDateTime agora = LocalDateTime.now();
        Duration pausado = pausas.stream().map(p -> p.duracao(agora)).reduce(Duration.ZERO, Duration::plus);
        Duration total = os.getDataInicio() == null ? Duration.ZERO
                : Duration.between(os.getDataInicio(), os.getDataFim() != null ? os.getDataFim() : agora);
        Duration trabalhado = total.minus(pausado);
        PausaServico atual = pausas.stream().filter(PausaServico::isEmCurso).reduce((a, b) -> b).orElse(null);
        return new Resumo(pausas, atual, trabalhado.isNegative() ? Duration.ZERO : trabalhado, pausado);
    }

    public List<PausaServico> pausas(OrdemServico os) {
        return pausaRepository.findByOrdemIdAndTenantIdOrderByInicioAsc(os.getId(), os.getTenant().getId());
    }

    /** Abre uma nova pausa para a ordem. */
    public PausaServico abrirPausa(OrdemServico os, PausaServico pausa) {
        pausa.setOrdemId(os.getId());
        pausa.setTenantId(os.getTenant().getId());
        return pausaRepository.save(pausa);
    }

    /** Fecha a pausa em curso (se houver) e limpa o motivo na ordem. */
    public void encerrarPausa(OrdemServico os, LocalDateTime agora) {
        pausaRepository.findFirstByOrdemIdAndTenantIdAndFimIsNullOrderByInicioDesc(os.getId(), os.getTenant().getId())
                .ifPresent(p -> {
                    p.setFim(agora);
                    pausaRepository.save(p);
                });
        os.setPausaMotivo(null);
    }

    /** Muda a cada pausa aberta ou encerrada; compõe a versão usada no acompanhamento em tempo real. */
    public String versao(OrdemServico os) {
        return pausas(os).size() + (os.isPausada() ? "p" : "");
    }

    static String formatar(Duration d) {
        long minutos = d.toMinutes();
        if (minutos < 60) {
            return minutos + " min";
        }
        return (minutos / 60) + "h " + String.format("%02d", minutos % 60) + "min";
    }
}
