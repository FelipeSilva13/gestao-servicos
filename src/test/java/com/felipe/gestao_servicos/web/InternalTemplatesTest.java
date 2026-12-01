package com.felipe.gestao_servicos.web;

import com.felipe.gestao_servicos.domain.Anexo;
import com.felipe.gestao_servicos.domain.Avaliacao;
import com.felipe.gestao_servicos.domain.Cliente;
import com.felipe.gestao_servicos.domain.Notificacao;
import com.felipe.gestao_servicos.domain.OrdemHistorico;
import com.felipe.gestao_servicos.domain.OrdemServico;
import com.felipe.gestao_servicos.domain.Servico;
import com.felipe.gestao_servicos.domain.PausaServico;
import com.felipe.gestao_servicos.domain.Tecnico;
import com.felipe.gestao_servicos.enums.MotivoPausa;
import com.felipe.gestao_servicos.enums.RespostaTecnico;
import com.felipe.gestao_servicos.service.ExecucaoOrdemService;
import com.felipe.gestao_servicos.enums.StatusOS;
import jakarta.servlet.ServletContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InternalTemplatesTest {

    private SpringTemplateEngine templateEngine;
    private ServletContext servletContext;
    private JakartaServletWebApplication webApplication;

    @BeforeEach
    void configurarTemplateEngine() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCacheable(false);

        templateEngine = new SpringTemplateEngine();
        templateEngine.setTemplateResolver(resolver);
        servletContext = new MockServletContext();
        webApplication = JakartaServletWebApplication.buildApplication(servletContext);
    }

    @Test
    void paginasInternasRenderizamComSeusModelos() {
        assertRenderiza("index", Map.of(
                "totalTecnicos", 2L,
                "totalClientes", 3L,
                "totalServicos", 3L,
                "totalOrdens", 1L,
                "ordensRecentes", List.of()));
        assertRenderiza("tecnicos/list", Map.of("tecnicos", List.of()));
        assertRenderiza("tecnicos/form", Map.of("tecnico", new Tecnico()));
        assertRenderiza("clientes/list", Map.of("clientes", List.of()));
        assertRenderiza("clientes/form", Map.of("cliente", new Cliente()));
        assertRenderiza("servicos/list", Map.of("servicos", List.of()));
        assertRenderiza("servicos/form", Map.of("servico", new Servico()));
        assertRenderiza("os/list", Map.of("ordens", List.of(), "StatusOS", StatusOS.values()));
        assertRenderiza("os/form", Map.of(
                "clientes", List.of(),
                "tecnicos", List.of(),
                "servicos", List.of(),
                "StatusOS", StatusOS.values()));
    }

    @Test
    void paginasDoPortalEDetalheRenderizamEmCadaEtapa() {
        Cliente cliente = new Cliente();
        cliente.setId(1L);
        cliente.setNome("Maria");
        cliente.setEmail("maria@cliente.com");

        Tecnico tecnico = new Tecnico();
        tecnico.setId(3L);
        tecnico.setNome("Carlos");

        OrdemHistorico evento = new OrdemHistorico();
        evento.setDescricao("Nova solicitação aberta");
        evento.setStatus(StatusOS.SOLICITADA);

        Anexo foto = new Anexo();
        foto.setId(9L);
        foto.setNomeOriginal("vazamento.jpg");
        foto.setContentType("image/jpeg");
        foto.setTamanho(2048L);
        Anexo pdf = new Anexo();
        pdf.setId(10L);
        pdf.setNomeOriginal("nota.pdf");
        pdf.setContentType("application/pdf");
        pdf.setTamanho(4_000_000L);

        Avaliacao avaliacao = new Avaliacao();
        avaliacao.setNotaServico(5);
        avaliacao.setNotaTecnico(4);
        avaliacao.setComentario("Ótimo");

        for (StatusOS status : StatusOS.values()) {
            OrdemServico os = new OrdemServico();
            os.setId(7L);
            os.setCliente(cliente);
            os.setStatus(status);
            os.setDescricaoProblema("Ar-condicionado pingando");
            os.setDataAgendada(LocalDateTime.now().plusDays(2));
            if (status != StatusOS.SOLICITADA) {
                os.setTecnico(tecnico);
                os.setOrcamentoValor(new BigDecimal("350.00"));
                os.setOrcamentoDescricao("Troca do dreno");
                os.setOrcamentoEnviadoEm(LocalDateTime.now());
            }

            Map<String, Object> detalhe = new HashMap<>();
            detalhe.put("ordem", os);
            detalhe.put("historico", List.of(evento));
            detalhe.put("anexos", List.of(foto, pdf));
            detalhe.put("avaliacao", status == StatusOS.FINALIZADA ? avaliacao : null);
            detalhe.put("versao", status + ":1");
            detalhe.put("extensoesAceitas", ".jpg,.pdf");
            detalhe.put("notificacoesNaoLidas", 3L);
            assertRenderiza("portal/ordem", detalhe);

            detalhe.put("avaliacao", null);
            assertRenderiza("portal/ordem", detalhe);

            detalhe.put("StatusOS", StatusOS.values());
            detalhe.put("tecnicos", List.of());
            detalhe.put("servicos", List.of());
            assertRenderiza("os/detalhe", detalhe);
        }

        OrdemServico aberta = new OrdemServico();
        aberta.setId(8L);
        aberta.setCliente(cliente);
        aberta.setStatus(StatusOS.FINALIZADA);
        assertRenderiza("portal/painel", Map.of(
                "cliente", cliente,
                "ordens", List.of(aberta),
                "filtro", "todas",
                "totalAndamento", 0L,
                "totalConcluidas", 1L,
                "totalOrcamentos", 0L,
                "avaliadas", Set.of(),
                "totalGeral", 1));
        assertRenderiza("portal/solicitacao", Map.of("servicos", List.of(), "extensoesAceitas", ".jpg"));
        assertRenderiza("agenda/calendario", Map.of(
                "inicioPadrao", java.time.LocalTime.of(8, 0),
                "fimPadrao", java.time.LocalTime.of(18, 0),
                "intervaloHoras", 4L));

        Notificacao notificacao = new Notificacao();
        notificacao.setId(1L);
        notificacao.setMensagem("OS-007: Orçamento enviado");
        assertRenderiza("notificacoes/list", Map.of("notificacoes", List.of(notificacao), "isCliente", true));
        assertRenderiza("notificacoes/list", Map.of("notificacoes", List.of(), "isCliente", false));

        assertRenderiza("clientes/acesso", Map.of("cliente", cliente, "senhaMinima", 8));
    }

    @Test
    void areaDoTecnicoEAcessoRenderizam() {
        Cliente cliente = new Cliente();
        cliente.setId(10L);
        cliente.setNome("Maria");
        cliente.setEndereco("Rua A, 1");
        Tecnico tecnico = new Tecnico();
        tecnico.setId(20L);
        tecnico.setNome("Carlos");
        tecnico.setEmail("carlos@empresa.com");

        OrdemServico os = new OrdemServico();
        os.setId(7L);
        os.setCliente(cliente);
        os.setTecnico(tecnico);
        os.setStatus(StatusOS.PENDENTE);
        os.setTecnicoResposta(RespostaTecnico.PENDENTE);

        assertRenderiza("tecnico/painel", Map.of(
                "tecnico", tecnico, "ordens", List.of(os), "filtro", "pendentes",
                "totalPendentes", 1, "totalAndamento", 0, "totalHistorico", 0));
        assertRenderiza("tecnico/painel", Map.of(
                "tecnico", tecnico, "ordens", List.of(), "filtro", "historico",
                "totalPendentes", 0, "totalAndamento", 0, "totalHistorico", 0));

        String pendente = assertRenderiza("tecnico/ordem", Map.of("ordem", os, "podeResponder", true, "anexos", List.of()));
        assertTrue(pendente.contains("/tecnico/ordens/7/aceitar"), "deve oferecer o aceite");
        assertTrue(pendente.contains("/tecnico/ordens/7/recusar"), "deve oferecer a recusa");
        assertFalse(pendente.contains("/acesso"), "o técnico não libera acessos");

        os.setTecnicoResposta(RespostaTecnico.RECUSADA);
        os.setTecnicoMotivoRecusa("Viajando");
        String recusada = assertRenderiza("tecnico/ordem", Map.of("ordem", os, "podeResponder", false, "anexos", List.of()));
        assertFalse(recusada.contains("/aceitar"), "não deve oferecer resposta depois de respondido");

        Map<String, Object> detalhe = new HashMap<>();
        detalhe.put("ordem", os);
        detalhe.put("StatusOS", StatusOS.values());
        detalhe.put("tecnicos", List.of(tecnico));
        detalhe.put("servicos", List.of());
        detalhe.put("historico", List.of());
        detalhe.put("anexos", List.of());
        detalhe.put("extensoesAceitas", ".jpg");
        assertTrue(assertRenderiza("os/detalhe", detalhe).contains("recusou este atendimento"),
                "a empresa vê a recusa do técnico");

        assertRenderiza("notificacoes/list", Map.of("notificacoes", List.of(), "isCliente", false, "isTecnico", true));

        // Execução: pronto para iniciar → em execução → pausado → finalizado
        os.setTecnicoResposta(RespostaTecnico.ACEITA);
        Map<String, Object> tela = new HashMap<>(Map.of("ordem", os, "podeResponder", false, "anexos", List.of(),
                "podeIniciar", true, "emExecucao", false, "motivosPausa", MotivoPausa.values()));
        String pronto = assertRenderiza("tecnico/ordem", tela);
        assertTrue(pronto.contains("/tecnico/ordens/7/iniciar"), "deve oferecer o início");
        assertFalse(pronto.contains("/pausar"), "não pausa antes de iniciar");

        LocalDateTime inicio = LocalDateTime.now().minusHours(2);
        os.setStatus(StatusOS.EM_EXECUCAO);
        os.setDataInicio(inicio);
        PausaServico almoco = new PausaServico();
        almoco.setMotivo(MotivoPausa.REFEICAO);
        almoco.setInicio(inicio.plusMinutes(30));
        almoco.setFim(inicio.plusMinutes(60));
        ExecucaoOrdemService.Resumo emCurso = new ExecucaoOrdemService.Resumo(List.of(almoco), null,
                Duration.ofMinutes(90), Duration.ofMinutes(30));
        tela.putAll(Map.of("podeIniciar", false, "emExecucao", true, "execucao", emCurso));
        String executando = assertRenderiza("tecnico/ordem", tela);
        assertTrue(executando.contains("/tecnico/ordens/7/pausar"), "deve oferecer a pausa");
        assertTrue(executando.contains("/tecnico/ordens/7/finalizar"), "deve oferecer a finalização");
        for (MotivoPausa m : MotivoPausa.values()) {
            assertTrue(executando.contains(m.getLabel()), "deve listar o motivo " + m.getLabel());
        }

        PausaServico material = new PausaServico();
        material.setMotivo(MotivoPausa.OUTROS);
        material.setObservacao("Chuva forte");
        material.setInicio(LocalDateTime.now().minusMinutes(10));
        os.setPausaMotivo(MotivoPausa.OUTROS);
        tela.put("execucao", new ExecucaoOrdemService.Resumo(List.of(almoco, material), material,
                Duration.ofMinutes(80), Duration.ofMinutes(40)));
        String pausado = assertRenderiza("tecnico/ordem", tela);
        assertTrue(pausado.contains("/tecnico/ordens/7/retomar"), "deve oferecer a retomada");
        assertFalse(pausado.contains("/tecnico/ordens/7/pausar"), "não pausa duas vezes");
        assertTrue(pausado.contains("Outros: Chuva forte"));

        detalhe.put("execucao", tela.get("execucao"));
        detalhe.put("versao", "EM_EXECUCAO:3:2p");
        String painelEmpresa = assertRenderiza("os/detalhe", detalhe);
        assertTrue(painelEmpresa.contains("Carlos pausou o atendimento: Outros: Chuva forte"), "a empresa vê a pausa");
        assertTrue(painelEmpresa.contains("/api/os/7/estado"), "o detalhe acompanha a ordem em tempo real");

        os.setStatus(StatusOS.FINALIZADA);
        os.setPausaMotivo(null);
        os.setDataFim(LocalDateTime.now());
        tela.putAll(Map.of("emExecucao", false, "execucao", emCurso));
        String finalizado = assertRenderiza("tecnico/ordem", tela);
        assertFalse(finalizado.contains("/finalizar"), "não finaliza duas vezes");
        assertTrue(finalizado.contains("1h 30min"), "mostra o tempo trabalhado");

        String acesso = assertRenderiza("tecnicos/acesso", Map.of("tecnico", tecnico, "senhaMinima", 8));
        assertTrue(acesso.contains("class=\"ver-senha\""), "a senha deve ter o botão de mostrar/ocultar");
        assertTrue(assertRenderiza("clientes/acesso", Map.of("cliente", cliente, "senhaMinima", 8)).contains("class=\"ver-senha\""));
    }

    @Test
    void liberarAcessoApareceSomenteParaAdministrador() {
        Tecnico tecnico = new Tecnico();
        tecnico.setId(20L);
        tecnico.setNome("Carlos");
        Cliente cliente = new Cliente();
        cliente.setId(10L);
        cliente.setNome("Maria");

        assertTrue(assertRenderiza("tecnicos/list", Map.of("tecnicos", List.of(tecnico), "isAdmin", true)).contains("/tecnicos/20/acesso"));
        assertFalse(assertRenderiza("tecnicos/list", Map.of("tecnicos", List.of(tecnico), "isAdmin", false)).contains("/acesso"));
        assertTrue(assertRenderiza("clientes/list", Map.of("clientes", List.of(cliente), "isAdmin", true)).contains("/clientes/10/acesso"));
        assertFalse(assertRenderiza("clientes/list", Map.of("clientes", List.of(cliente), "isAdmin", false)).contains("/acesso"));
    }

    @Test
    void contadorDeNotificacoesApareceNoSino() {
        WebContext context = new WebContext(
                webApplication.buildExchange(new MockHttpServletRequest(servletContext), new MockHttpServletResponse()),
                Locale.forLanguageTag("pt-BR"));
        context.setVariable("tecnicos", List.of());
        context.setVariable("notificacoesNaoLidas", 4L);
        String html = templateEngine.process("tecnicos/list", context);
        assertTrue(html.contains(">4</span>"), "o sino deve mostrar a quantidade de não lidas");
    }

    private String assertRenderiza(String template, Map<String, Object> variables) {
        WebContext context = new WebContext(
            webApplication.buildExchange(
                new MockHttpServletRequest(servletContext),
                new MockHttpServletResponse()),
                Locale.forLanguageTag("pt-BR"));
        variables.forEach(context::setVariable);

        String html = assertDoesNotThrow(() -> templateEngine.process(template, context), template);
        assertFalse(html.isBlank(), template + " deve produzir HTML");
        assertTrue(html.contains("class=\"menu\""), template + " deve usar a navegação compartilhada");
        assertTrue(html.contains("class=\"topbar\""), template + " deve usar a barra superior compartilhada");
        assertTrue(html.contains("name=\"viewport\""), template + " deve declarar viewport móvel");
        assertEquals(1, html.split("<!DOCTYPE html>", -1).length - 1, template + " deve conter um único documento HTML");
        return html;
    }
}