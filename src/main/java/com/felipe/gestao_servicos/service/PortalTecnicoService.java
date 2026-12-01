package com.felipe.gestao_servicos.service;

import com.felipe.gestao_servicos.config.multitenancy.TenantUserDetails;
import com.felipe.gestao_servicos.domain.OrdemServico;
import com.felipe.gestao_servicos.domain.PausaServico;
import com.felipe.gestao_servicos.domain.Tecnico;
import com.felipe.gestao_servicos.enums.MotivoPausa;
import com.felipe.gestao_servicos.enums.RespostaTecnico;
import com.felipe.gestao_servicos.enums.StatusOS;
import com.felipe.gestao_servicos.repository.OrdemServicoRepository;
import com.felipe.gestao_servicos.repository.TecnicoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** Casos de uso da área do técnico: sempre restritos às ordens designadas ao técnico autenticado. */
@Service
public class PortalTecnicoService {

    private static final int MOTIVO_MAXIMO = 500;
    private static final int OBSERVACAO_PAUSA_MAXIMA = 255;

    private final OrdemServicoRepository ordemRepository;
    private final TecnicoRepository tecnicoRepository;
    private final EventoOrdemService eventos;
    private final ExecucaoOrdemService execucao;

    public PortalTecnicoService(OrdemServicoRepository ordemRepository, TecnicoRepository tecnicoRepository,
                                EventoOrdemService eventos, ExecucaoOrdemService execucao) {
        this.execucao = execucao;
        this.ordemRepository = ordemRepository;
        this.tecnicoRepository = tecnicoRepository;
        this.eventos = eventos;
    }

    public Tecnico tecnicoAtual() {
        TenantUserDetails u = usuario();
        return tecnicoRepository.findByIdAndTenant_Id(u.getTecnicoId(), u.getTenantId())
                .orElseThrow(() -> new IllegalStateException("Técnico da sessão não encontrado"));
    }

    public List<OrdemServico> minhasOrdens() {
        TenantUserDetails u = usuario();
        return ordemRepository.findByTecnico_IdAndTenant_IdOrderByDataCriacaoDesc(u.getTecnicoId(), u.getTenantId());
    }

    public OrdemServico minhaOrdem(Long id) {
        TenantUserDetails u = usuario();
        return ordemRepository.findByIdAndTecnico_IdAndTenant_Id(id, u.getTecnicoId(), u.getTenantId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Ordem de serviço não encontrada"));
    }

    /** O técnico aceita o atendimento para o qual a empresa o designou. */
    @Transactional
    public OrdemServico aceitar(Long id) {
        OrdemServico os = aguardandoResposta(id);
        os.setTecnicoResposta(RespostaTecnico.ACEITA);
        os.setTecnicoRespondidoEm(LocalDateTime.now());
        os.setTecnicoMotivoRecusa(null);
        OrdemServico salvo = ordemRepository.save(os);
        eventos.registrar(salvo, "Técnico " + os.getTecnico().getNome() + " confirmou o atendimento",
                EventoOrdemService.Destino.EQUIPE);
        return salvo;
    }

    /** O técnico recusa o atendimento; a empresa é avisada para designar outro técnico. */
    @Transactional
    public OrdemServico recusar(Long id, String motivo) {
        OrdemServico os = aguardandoResposta(id);
        String motivoLimpo = motivo == null || motivo.isBlank() ? null : motivo.trim();
        if (motivoLimpo != null && motivoLimpo.length() > MOTIVO_MAXIMO) {
            motivoLimpo = motivoLimpo.substring(0, MOTIVO_MAXIMO);
        }
        os.setTecnicoResposta(RespostaTecnico.RECUSADA);
        os.setTecnicoRespondidoEm(LocalDateTime.now());
        os.setTecnicoMotivoRecusa(motivoLimpo);
        OrdemServico salvo = ordemRepository.save(os);
        // Recusa não entra na linha do tempo do cliente: só a equipe é avisada
        eventos.avisarEquipe(salvo, "Técnico " + os.getTecnico().getNome() + " recusou o atendimento"
                + (motivoLimpo != null ? " (" + motivoLimpo + ")" : "") + ". Designe outro técnico.");
        return salvo;
    }

    /** O técnico chegou ao local e começa a executar o serviço. */
    @Transactional
    public OrdemServico iniciar(Long id) {
        OrdemServico os = aceitaEmAberto(id);
        if (os.getStatus() == StatusOS.EM_EXECUCAO) {
            throw new RegraNegocioException("O atendimento já está em execução");
        }
        if (os.getStatus() == StatusOS.AGUARDANDO_APROVACAO) {
            throw new RegraNegocioException("O orçamento ainda aguarda aprovação do cliente");
        }
        os.setStatus(StatusOS.EM_EXECUCAO);
        if (os.getDataInicio() == null) {
            os.setDataInicio(LocalDateTime.now());
        }
        OrdemServico salvo = ordemRepository.save(os);
        eventos.registrar(salvo, "Técnico " + os.getTecnico().getNome() + " iniciou o atendimento",
                EventoOrdemService.Destino.TODOS);
        return salvo;
    }

    /** Interrompe temporariamente a execução; a equipe é avisada do motivo. */
    @Transactional
    public OrdemServico pausar(Long id, MotivoPausa motivo, String observacao) {
        OrdemServico os = emExecucao(id);
        if (os.isPausada()) {
            throw new RegraNegocioException("O atendimento já está pausado");
        }
        if (motivo == null) {
            throw new RegraNegocioException("Informe o motivo da pausa");
        }
        String detalhe = observacao == null || observacao.isBlank() ? null : observacao.trim();
        if (motivo == MotivoPausa.OUTROS && detalhe == null) {
            throw new RegraNegocioException("Descreva o motivo da pausa");
        }
        if (detalhe != null && detalhe.length() > OBSERVACAO_PAUSA_MAXIMA) {
            detalhe = detalhe.substring(0, OBSERVACAO_PAUSA_MAXIMA);
        }
        PausaServico pausa = new PausaServico();
        pausa.setMotivo(motivo);
        pausa.setObservacao(detalhe);
        pausa.setInicio(LocalDateTime.now());
        execucao.abrirPausa(os, pausa);

        os.setPausaMotivo(motivo);
        OrdemServico salvo = ordemRepository.save(os);
        // Pausas são internas: não entram na linha do tempo do cliente
        eventos.avisarEquipe(salvo, "Técnico " + os.getTecnico().getNome() + " pausou o atendimento ("
                + pausa.getDescricao() + ")");
        return salvo;
    }

    /** Volta a executar o serviço depois de uma pausa. */
    @Transactional
    public OrdemServico retomar(Long id) {
        OrdemServico os = emExecucao(id);
        if (!os.isPausada()) {
            throw new RegraNegocioException("O atendimento não está pausado");
        }
        execucao.encerrarPausa(os, LocalDateTime.now());
        OrdemServico salvo = ordemRepository.save(os);
        eventos.avisarEquipe(salvo, "Técnico " + os.getTecnico().getNome() + " retomou o atendimento");
        return salvo;
    }

    /** Conclui o serviço: o cliente é convidado a avaliar e a equipe é avisada. */
    @Transactional
    public OrdemServico finalizar(Long id) {
        OrdemServico os = emExecucao(id);
        LocalDateTime agora = LocalDateTime.now();
        if (os.getPausaMotivo() != null) {
            execucao.encerrarPausa(os, agora);
        }
        os.finalizar(agora);
        OrdemServico salvo = ordemRepository.save(os);
        eventos.registrar(salvo, "Atendimento concluído. Conte como foi avaliando o serviço.",
                EventoOrdemService.Destino.CLIENTE);
        eventos.avisarEquipe(salvo, "Técnico " + os.getTecnico().getNome() + " finalizou o atendimento"
                + " (tempo trabalhado: " + execucao.resumo(salvo).getTrabalhadoFormatado() + ")");
        return salvo;
    }

    private OrdemServico aceitaEmAberto(Long id) {
        OrdemServico os = minhaOrdem(id);
        if (os.getStatus().isEncerrado()) {
            throw new RegraNegocioException("Esta ordem já foi encerrada");
        }
        if (os.getTecnicoResposta() != RespostaTecnico.ACEITA) {
            throw new RegraNegocioException("Aceite o atendimento antes de iniciá-lo");
        }
        return os;
    }

    private OrdemServico emExecucao(Long id) {
        OrdemServico os = aceitaEmAberto(id);
        if (os.getStatus() != StatusOS.EM_EXECUCAO) {
            throw new RegraNegocioException("Inicie o atendimento primeiro");
        }
        return os;
    }

    private OrdemServico aguardandoResposta(Long id) {
        OrdemServico os = minhaOrdem(id);
        if (os.getStatus().isEncerrado()) {
            throw new RegraNegocioException("Esta ordem já foi encerrada");
        }
        if (os.getTecnicoResposta() != RespostaTecnico.PENDENTE) {
            throw new RegraNegocioException("Você já respondeu a este atendimento");
        }
        return os;
    }

    private static TenantUserDetails usuario() {
        TenantUserDetails u = UsuarioAtual.obrigatorio();
        if (!u.isTecnico()) {
            throw new IllegalStateException("Usuário não pertence à área do técnico");
        }
        return u;
    }
}
