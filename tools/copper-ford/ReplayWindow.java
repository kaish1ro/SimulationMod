package com.eternity.simulation.village;

import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.nio.file.*;
import java.util.*;
import java.util.jar.JarFile;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

public final class ReplayWindow {
    private final JFrame window = new JFrame("Медный Брод • Повторная генерация");
    private final JComboBox<ReplayFiles.Site> worlds = new JComboBox<>();
    private final JTextArea info = new JTextArea(9, 56);
    private final JButton rebuild = new JButton("Построить заново");
    private final JButton pause = new JButton("Только рельеф");
    private final JButton copy = new JButton("Скопировать /tp");
    private final JButton refresh = new JButton("Обновить список");
    private final Path profile;
    private String errors;

    private static void compatible(Path profile) throws Exception {
        try (JarFile jar = new JarFile(profile.resolve("mods/simulation-0.1.0.jar").toFile())) {
            if (jar.getEntry("com/eternity/simulation/village/ReplayMode.class") == null)
                throw new java.io.IOException("Мод не поддерживает сброс. Установи версию с ReplayMode.");
        }
    }

    private ReplayFiles.Site selected() { return (ReplayFiles.Site) worlds.getSelectedItem(); }

    private void describe() {
        var site = selected();
        rebuild.setEnabled(site != null);
        pause.setEnabled(site != null);
        copy.setEnabled(site != null);
        if (site == null) {
            info.setText("Нет поддерживаемых миров. Нужна готовая деревня версии 21.\n" + errors);
            return;
        }
        String mode = switch(site.version()) {
            case ReplayMode.PAUSED -> "Строительство на паузе";
            case ReplayMode.REJECTED -> "Площадка отклонена";
            case ReplayMode.REBUILD -> "Ожидается завершение стройки";
            default -> "Деревня готова";
        };
        info.setText(mode + "     •     Сид " + site.seed() + "\nУчасток сброса     " + site.bounds()
                + "\nОбзор с высоты     " + site.teleport()
                + "\n\nОба режима сбрасывают 182 чанка по всей высоте мира."
                + "\nВнутри пропадут постройки, сундуки и мобы. Сначала будет создана"
                + "\nполная копия мира в папке CopperFord-backups."
                + (site.move() ? "\n\nПерсонаж переместится в полёт над спавном (Y 270)."
                    : "\n\nПозиция персонажа останется прежней."));
    }

    private void reload() {
        errors = "";
        worlds.removeAllItems();
        try {
            compatible(profile);
            var sites = new ArrayList<ReplayFiles.Site>();
            try (var dirs = Files.list(profile.resolve("saves"))) {
                for (Path dir : dirs.toList()) {
                    if (!Files.isRegularFile(dir.resolve(ReplayFiles.STATE))) continue;
                    try { sites.add(ReplayFiles.inspect(dir)); }
                    catch (Exception e) { errors += "\n" + dir.getFileName() + " — " + e.getMessage(); }
                }
            }
            sites.sort(Comparator.comparingLong(ReplayFiles.Site::lastPlayed).reversed());
            sites.forEach(worlds::addItem);
        } catch (Exception e) { errors = e.getMessage(); }
        describe();
    }

    private void run(boolean build) {
        var site = selected();
        String action = build ? "Построить заново" : "Только рельеф";
        String message = "Мир «" + site + "»\n" + site.bounds()
                + "\nВсе изменения внутри участка будут потеряны, включая постройки и вещи."
                + "\nОстальные чанки не сбрасываются. Перед записью создаётся полная копия."
                + (site.move() ? "\nИгрок будет перенесён в полёт над спавном." : "")
                + (build ? "\nПри входе мод проверит прежнюю площадку и начнёт стройку."
                         : "\nПри входе участок загрузится по сиду без деревни.")
                + "\n\nСбросить этот участок?";
        if (JOptionPane.showOptionDialog(window, message, action, JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE, null, new Object[]{"Отмена", action}, "Отмена") != 1) return;
        for (var c : new JComponent[]{pause, rebuild, worlds, refresh, copy}) c.setEnabled(false);
        window.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        info.setText("Проверяю сохранение и создаю копию. Не открывай мир до завершения.");
        new SwingWorker<Path, Void>() {
            protected Path doInBackground() throws Exception {
                compatible(profile);
                return ReplayFiles.apply(site, build);
            }
            protected void done() {
                try {
                    Path backup = get();
                    JOptionPane.showMessageDialog(window, "Сброс подготовлен. Открой тот же мир «" + site + "».\n"
                            + (build ? "Дождись готовности по /simvillage и только потом лети к деревне."
                                    : "Для стройки выйди из мира и выбери «Построить заново».")
                            + "\n" + site.teleport() + "\n\nРезервная копия\n" + backup);
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(window, Objects.toString(e.getCause(), e.toString()),
                            "Сброс не завершён", JOptionPane.ERROR_MESSAGE);
                } finally {
                    window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                    worlds.setEnabled(true);
                    refresh.setEnabled(true);
                    reload();
                    for (int i = 0; i < worlds.getItemCount(); i++)
                        if (worlds.getItemAt(i).world().equals(site.world())) worlds.setSelectedIndex(i);
                }
            }
        }.execute();
    }

    private ReplayWindow(Path profile) {
        this.profile = profile;
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        var panel = new JPanel(new BorderLayout(12, 14));
        panel.setBorder(new EmptyBorder(20, 22, 18, 22));
        var heading = new JLabel("Медный Брод");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 24f));
        var top = new JPanel(new GridLayout(3, 1, 0, 5));
        top.add(heading);
        top.add(new JLabel("Выйди из мира в главное меню. После замены мода полностью перезапусти игру."));
        var picker = new JPanel(new BorderLayout(10, 0));
        picker.add(worlds);
        picker.add(refresh, BorderLayout.EAST);
        top.add(picker);
        panel.add(top, BorderLayout.NORTH);
        info.setEditable(false);
        info.setBorder(new EmptyBorder(12, 12, 12, 12));
        info.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        panel.add(new JScrollPane(info), BorderLayout.CENTER);
        var buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(copy);
        buttons.add(pause);
        buttons.add(rebuild);
        panel.add(buttons, BorderLayout.SOUTH);
        worlds.addActionListener(e -> describe());
        refresh.addActionListener(e -> reload());
        copy.addActionListener(e -> Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new StringSelection(selected().teleport()), null));
        rebuild.addActionListener(e -> run(true));
        pause.addActionListener(e -> run(false));
        window.setContentPane(panel);
        reload();
        window.pack();
        window.setLocationRelativeTo(null);
        window.setVisible(true);
    }

    public static void main(String[] args) throws Exception {
        Path profile = Path.of(ReplayWindow.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParent();
        if (args.length == 1 && args[0].equals("--check")) {
            compatible(profile);
            try (var dirs = Files.list(profile.resolve("saves"))) {
                for (Path dir : dirs.toList()) if (Files.isRegularFile(dir.resolve(ReplayFiles.STATE))) {
                    var site = ReplayFiles.inspect(dir);
                    System.out.println(site + " " + site.bounds() + " " + site.teleport() + " " + site.version());
                }
            }
            return;
        }
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        SwingUtilities.invokeLater(() -> new ReplayWindow(profile));
    }
}
