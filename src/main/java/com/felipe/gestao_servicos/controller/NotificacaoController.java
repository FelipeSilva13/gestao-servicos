package com.felipe.gestao_servicos.controller;

import com.felipe.gestao_servicos.domain.Notificacao;
import com.felipe.gestao_servicos.service.NotificacaoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Endpoints JSON das notificações, consultados pelo sino do layout. */
@RestController
@RequestMapping("/notificacoes")
public class NotificacaoController {

    private final NotificacaoService service;

    public NotificacaoController(NotificacaoService service) {
        this.service = service;
    }

    /**
     * Consultado periodicamente para atualizar o contador do sino e exibir avisos instantâneos.
     *
     * @param apos id da última notificação já conhecida pela tela; sem ele, só devolve o ponto de partida
     */
    @GetMapping("/contagem")
    public Map<String, Object> contagem(@RequestParam(required = false) Long apos) {
        List<Map<String, Object>> novas = apos == null ? List.of()
                : service.novasDoUsuarioAtual(apos).stream().map(NotificacaoController::resumo).toList();
        return Map.of(
                "naoLidas", service.contarNaoLidasDoUsuarioAtual(),
                "ultimoId", service.ultimoIdDoUsuarioAtual(),
                "novas", novas);
    }

    private static Map<String, Object> resumo(Notificacao n) {
        return Map.of("id", n.getId(), "mensagem", n.getMensagem(), "url", "/notificacoes/" + n.getId());
    }
}
