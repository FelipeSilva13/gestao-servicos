package com.felipe.gestao_servicos.enums;

/** Motivo informado pelo técnico ao pausar a execução de um atendimento. */
public enum MotivoPausa {
    REFEICAO("Refeição"),
    AGUARDANDO_MATERIAL("Aguardando material"),
    FIM_EXPEDIENTE("Final de expediente"),
    OUTROS("Outros");

    private final String label;

    MotivoPausa(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
