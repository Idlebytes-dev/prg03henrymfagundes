package br.com.ifba.simulacao.view;

import br.com.ifba.infrastructure.view.TarefaDaInterface;
import br.com.ifba.simulacao.fisica.PrecisionMillis;
import br.com.ifba.simulacao.persistence.controller.SimulacaoPersistenciaIController;
import br.com.ifba.simulacao.persistence.dto.ResumoCorridaSalva;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/**
 * Consulta e exclusão do histórico de simulações persistidas no PostgreSQL.
 */
public final class TelaHistoricoSimulacoes extends JDialog {

    private static final DateTimeFormatter DATA_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.systemDefault());

    private final SimulacaoPersistenciaIController controller;
    private final DefaultTableModel modelo;
    private final JTable tabela;
    private final JButton btnAtualizar = PitWallTheme.createSecondaryButton("Atualizar");
    private final JButton btnExcluir = PitWallTheme.createDangerButton("Excluir Selecionada");
    private final JLabel lblResumo = PitWallTheme.createLabel("Carregando histórico...",
            PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY);
    private List<ResumoCorridaSalva> itens = List.of();

    public TelaHistoricoSimulacoes(Frame owner, SimulacaoPersistenciaIController controller) {
        super(owner, "ApexOptima — Histórico de Simulações Salvas (PostgreSQL)", true);
        this.controller = Objects.requireNonNull(controller, "controller é obrigatório");

        getContentPane().setBackground(PitWallTheme.BG_CANVAS);
        setLayout(new BorderLayout(0, 8));

        JPanel header = PitWallTheme.createPanel(PitWallTheme.BG_HEADER);
        header.setLayout(new BorderLayout(8, 0));
        header.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        header.add(PitWallTheme.createLabel("HISTÓRICO DE SIMULAÇÕES PERSISTIDAS (SPRING DATA JPA)",
                PitWallTheme.FONT_SECTION, PitWallTheme.ACCENT_CYAN), BorderLayout.WEST);

        modelo = new DefaultTableModel(new String[]{
                "ID", "DATA", "CIRCUITO", "CENÁRIO", "DUELO", "VOLTAS", "BANDEIRA", "RECOMENDAÇÃO", "SALDO", "BOXES", "USUÁRIO"
        }, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        tabela = new JTable(modelo);
        tabela.setBackground(PitWallTheme.BG_ROW_EVEN);
        tabela.setForeground(PitWallTheme.TEXT_PRIMARY);
        tabela.setRowHeight(24);
        tabela.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabela.setFillsViewportHeight(true);
        tabela.getTableHeader().setBackground(PitWallTheme.BG_HEADER);
        tabela.getTableHeader().setForeground(PitWallTheme.TEXT_SECONDARY);
        tabela.getTableHeader().setFont(PitWallTheme.FONT_BADGE);
        tabela.getSelectionModel().addListSelectionListener(e ->
                btnExcluir.setEnabled(tabela.getSelectedRow() >= 0));

        JScrollPane scroll = new JScrollPane(tabela);
        PitWallTheme.styleScrollPane(scroll);
        scroll.setPreferredSize(new Dimension(1020, 380));

        JPanel footer = PitWallTheme.createPanel(PitWallTheme.BG_HEADER);
        footer.setLayout(new BorderLayout(8, 0));
        footer.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        footer.add(lblResumo, BorderLayout.WEST);

        JPanel acoes = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        acoes.setOpaque(false);
        btnExcluir.setEnabled(false);
        btnAtualizar.addActionListener(e -> carregar());
        btnExcluir.addActionListener(e -> excluirSelecionada());
        JButton btnFechar = PitWallTheme.createSecondaryButton("Fechar");
        btnFechar.addActionListener(e -> dispose());
        acoes.add(btnAtualizar);
        acoes.add(btnExcluir);
        acoes.add(btnFechar);
        footer.add(acoes, BorderLayout.EAST);

        add(header, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);

        pack();
        setLocationRelativeTo(owner);
        carregar();
    }

    private void carregar() {
        TarefaDaInterface.executar(this, btnAtualizar, controller::listarHistorico, this::preencherTabela);
    }

    private void preencherTabela(List<ResumoCorridaSalva> lista) {
        this.itens = lista;
        modelo.setRowCount(0);
        for (ResumoCorridaSalva r : lista) {
            modelo.addRow(new Object[]{
                    r.id(),
                    DATA_FMT.format(r.criadoEm()),
                    r.circuitoNome(),
                    r.cenarioNome(),
                    r.pilotoAlvo() + " vs " + r.pilotoRival(),
                    r.voltasConcluidas() + "/" + r.totalVoltas(),
                    r.bandeiraFinal().getSiglaPtBr(),
                    r.chamadaPrincipal(),
                    PrecisionMillis.formatSignedSeconds3(r.ganhoEsperadoMs()),
                    r.totalParadas(),
                    r.usuarioLogin()
            });
        }
        lblResumo.setText(lista.size() + " simulação(ões) salva(s) no PostgreSQL.");
        btnExcluir.setEnabled(false);
    }

    private void excluirSelecionada() {
        int row = tabela.getSelectedRow();
        if (row < 0 || row >= itens.size()) {
            return;
        }
        ResumoCorridaSalva alvo = itens.get(row);
        if (JOptionPane.showConfirmDialog(this,
                "Excluir a simulação #" + alvo.id() + " (" + alvo.circuitoNome() + ")?",
                "Confirmar exclusão", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        TarefaDaInterface.executar(this, btnExcluir, () -> {
            controller.excluir(alvo.id());
            return controller.listarHistorico();
        }, this::preencherTabela);
    }
}
