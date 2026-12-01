package com.felipe.gestao_servicos.domain;

import com.felipe.gestao_servicos.enums.MotivoPausa;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.LocalDateTime;

/** Intervalo em que o técnico pausou a execução de uma ordem de serviço. */
@Entity
@Table(name = "os_pausas")
@Data
@NoArgsConstructor
public class PausaServico {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ordem_id", nullable = false)
    private Long ordemId;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private MotivoPausa motivo;

    @Column(length = 255)
    private String observacao;

    @Column(nullable = false)
    private LocalDateTime inicio;

    /** Vazio enquanto a pausa estiver em curso. */
    private LocalDateTime fim;

    public boolean isEmCurso() {
        return fim == null;
    }

    public Duration duracao(LocalDateTime agora) {
        return Duration.between(inicio, fim != null ? fim : agora);
    }

    /** Motivo para exibição, com o detalhe digitado quando houver. */
    public String getDescricao() {
        return observacao == null ? motivo.getLabel() : motivo.getLabel() + ": " + observacao;
    }
}
