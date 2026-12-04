package dar.game.client;

import dar.game.shared.GameMode;
import dar.game.shared.GameService;
import dar.game.shared.GameState;
import dar.game.shared.GameStatus;
import dar.game.shared.PlayerSession;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.border.Border;

public final class GameClient extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final String WELCOME = "welcome";
    private static final String MATCH = "match";
    private static final int[][] WELCOME_BOARD = {
            {0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 1, 0, 0},
            {0, 0, 0, 1, 2, 0, 0},
            {0, 0, 1, 2, 2, 0, 0},
            {0, 1, 2, 1, 2, 0, 0}
    };
    private final String host;
    private final int port;
    private GameService service;
    private JmsSubscriber subscriber;
    private PlayerSession player;
    private GameState state;
    private boolean busy;
    private boolean pendingRefresh;
    private boolean closing;

    private final CardLayout screenLayout = new CardLayout();
    private final JPanel screens = AtelierStyle.panel(screenLayout);
    private final JPanel welcomeScreen = AtelierStyle.panel(new GridBagLayout());
    private final JPanel matchScreen = AtelierStyle.panel(new BorderLayout(0, 12));
    private final JRadioButton computerMode = new JRadioButton("Contre l’ordinateur", true);
    private final JRadioButton friendMode = new JRadioButton("Avec un ami");
    private final JTextField nameField = new JTextField(16);
    private final JButton joinButton = AtelierStyle.button("Rejoindre", true);
    private final JButton retryButton = AtelierStyle.button("Réessayer", false);
    private final JLabel welcomeMessage = AtelierStyle.label("Connexion au serveur…", 12, false);

    private final JButton nextButton = AtelierStyle.button("Nouvelle manche", true);
    private final JButton refreshButton = AtelierStyle.button("Actualiser", false);
    private final JButton leaveButton = AtelierStyle.button("Quitter la partie", false);
    private final JButton[] columns = new JButton[7];
    private final AtelierBoard board = new AtelierBoard(460);
    private final JLabel playerOneLabel = AtelierStyle.label("Joueur rouge", 14, true);
    private final JLabel playerTwoLabel = AtelierStyle.label("Joueur jaune", 14, true);
    private final JLabel scoreLabel = AtelierStyle.title("0 : 0", 37);
    private final JLabel roundLabel = AtelierStyle.label("Manche 1", 12, true);
    private final JLabel statusLabel = AtelierStyle.title("En attente d’un ami", 22);
    private final JTextArea eventsArea = new JTextArea(4, 23);

    private GameClient(String host, int port) {
        super("Puissance 4 · DAR");
        this.host = host;
        this.port = port;
        buildWindow();
        connect();
    }

    private void buildWindow() {
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(760, 610));
        Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(930, usable.width), Math.min(790, usable.height));
        setLocationRelativeTo(null);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) {
                if (closing) { return; }
                closing = true;
                setVisible(false);
                if (!busy) { closeConnection(); }
            }
        });

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(AtelierStyle.PAPER);
        setContentPane(root);
        root.add(header(), BorderLayout.NORTH);
        buildWelcome();
        buildMatch();
        screens.add(welcomeScreen, WELCOME);
        screens.add(matchScreen, MATCH);
        root.add(screens, BorderLayout.CENTER);
        screenLayout.show(screens, WELCOME);

        joinButton.addActionListener(event -> join());
        retryButton.addActionListener(event -> connect());
        nameField.addActionListener(event -> {
            if (joinButton.isEnabled()) { join(); }
        });
        getRootPane().setDefaultButton(joinButton);
        nextButton.addActionListener(event -> nextRound());
        refreshButton.addActionListener(event -> refresh());
        leaveButton.addActionListener(event -> leave());
        updateButtons();
    }

    private JPanel header() {
        JPanel header = AtelierStyle.panel(new BorderLayout());
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, AtelierStyle.LINE),
                BorderFactory.createEmptyBorder(13, 28, 13, 28)));
        JLabel brand = AtelierStyle.label("Puissance 4", 16, true);
        brand.setIcon(AtelierStyle.chip(AtelierStyle.GREEN));
        brand.setIconTextGap(9);
        JLabel project = AtelierStyle.label("Mini-projet DAR", 12, false);
        project.setForeground(AtelierStyle.MUTED);
        header.add(brand, BorderLayout.WEST);
        header.add(project, BorderLayout.EAST);
        return header;
    }

    private void buildWelcome() {
        JPanel content = AtelierStyle.panel(null);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        JLabel heading = AtelierStyle.title("À toi de jouer.", 49);
        heading.setAlignmentX(JComponent.CENTER_ALIGNMENT);
        JLabel subtitle = AtelierStyle.label("Aligne quatre jetons pour gagner la manche.", 15, false);
        subtitle.setAlignmentX(JComponent.CENTER_ALIGNMENT);
        subtitle.setForeground(AtelierStyle.MUTED);
        content.add(heading);
        content.add(Box.createVerticalStrut(5));
        content.add(subtitle);
        content.add(Box.createVerticalStrut(28));

        JPanel choices = AtelierStyle.panel(new GridLayout(1, 2, 32, 0));
        JPanel preview = AtelierStyle.panel(new BorderLayout(0, 8));
        AtelierBoard example = new AtelierBoard(286);
        example.getAccessibleContext().setAccessibleName("Exemple de plateau");
        example.showBoard(WELCOME_BOARD);
        preview.add(example, BorderLayout.CENTER);
        JPanel colors = AtelierStyle.panel(new BorderLayout());
        colors.add(AtelierStyle.label("Joueur rouge", 11, false), BorderLayout.WEST);
        colors.add(AtelierStyle.label("Joueur jaune", 11, false), BorderLayout.EAST);
        preview.add(colors, BorderLayout.SOUTH);
        choices.add(preview);
        JPanel formArea = AtelierStyle.panel(new BorderLayout());
        formArea.add(welcomeForm(), BorderLayout.CENTER);
        choices.add(formArea);
        content.add(choices);
        welcomeScreen.add(content);
    }

    private JPanel welcomeForm() {
        JPanel form = AtelierStyle.panel(null);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        ButtonGroup modes = new ButtonGroup();
        modes.add(computerMode);
        modes.add(friendMode);
        addLeft(form, AtelierStyle.label("Choisir le mode", 14, true));
        form.add(Box.createVerticalStrut(7));
        addLeft(form, modeCard(computerMode, "Commencer tout de suite"));
        form.add(Box.createVerticalStrut(7));
        addLeft(form, modeCard(friendMode, "Jouer à deux, chacun sur sa fenêtre"));
        form.add(Box.createVerticalStrut(13));

        JLabel nameLabel = AtelierStyle.label("Ton nom", 13, true);
        nameLabel.setLabelFor(nameField);
        addLeft(form, nameLabel);
        form.add(Box.createVerticalStrut(5));
        nameField.setFont(AtelierStyle.font(14, false));
        nameField.setForeground(AtelierStyle.INK);
        nameField.setBackground(AtelierStyle.PANEL);
        nameField.setCaretColor(AtelierStyle.GREEN);
        nameField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(AtelierStyle.LINE, 1, true),
                BorderFactory.createEmptyBorder(6, 9, 6, 9)));
        JPanel nameRow = AtelierStyle.panel(new BorderLayout(8, 0));
        nameRow.add(nameField, BorderLayout.CENTER);
        nameRow.add(joinButton, BorderLayout.EAST);
        addLeft(form, nameRow);
        form.add(Box.createVerticalStrut(7));
        welcomeMessage.setForeground(AtelierStyle.MUTED);
        JPanel connection = AtelierStyle.panel(new BorderLayout(8, 0));
        connection.add(welcomeMessage, BorderLayout.CENTER);
        connection.add(retryButton, BorderLayout.EAST);
        addLeft(form, connection);
        return form;
    }

    private static void addLeft(JPanel panel, JComponent component) {
        component.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        panel.add(component);
    }

    private JPanel modeCard(JRadioButton mode, String detail) {
        JPanel card = new JPanel(new BorderLayout());
        mode.setOpaque(false);
        mode.setForeground(AtelierStyle.INK);
        mode.setFont(AtelierStyle.font(13, true));
        JLabel description = AtelierStyle.label(detail, 11, false);
        description.setForeground(AtelierStyle.MUTED);
        description.setBorder(BorderFactory.createEmptyBorder(0, 25, 0, 0));
        card.add(mode, BorderLayout.NORTH);
        card.add(description, BorderLayout.SOUTH);

        Consumer<Boolean> showSelection = selected -> {
            Border outline = BorderFactory.createLineBorder(
                    selected ? AtelierStyle.GREEN : AtelierStyle.LINE, 1, true);
            card.setBorder(BorderFactory.createCompoundBorder(outline,
                    BorderFactory.createEmptyBorder(3, 5, 5, 7)));
            card.setBackground(selected ? AtelierStyle.PANEL : AtelierStyle.PAPER);
        };
        mode.addItemListener(event -> showSelection.accept(mode.isSelected()));
        showSelection.accept(mode.isSelected());
        return card;
    }

    private void buildMatch() {
        matchScreen.setBorder(BorderFactory.createEmptyBorder(14, 26, 19, 26));
        matchScreen.add(scoreBar(), BorderLayout.NORTH);
        matchScreen.add(boardControls(), BorderLayout.CENTER);

        JPanel footer = AtelierStyle.panel(new GridLayout(1, 2, 20, 0));
        JPanel status = AtelierStyle.panel(new BorderLayout(0, 7));
        JPanel turn = AtelierStyle.panel(new BorderLayout(0, 2));
        roundLabel.setForeground(AtelierStyle.MUTED);
        turn.add(roundLabel, BorderLayout.NORTH);
        turn.add(statusLabel, BorderLayout.CENTER);
        status.add(turn, BorderLayout.NORTH);
        JPanel actions = AtelierStyle.panel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        actions.add(nextButton);
        actions.add(refreshButton);
        actions.add(leaveButton);
        status.add(actions, BorderLayout.SOUTH);
        footer.add(status);
        footer.add(eventLog());
        matchScreen.add(footer, BorderLayout.SOUTH);
    }

    private JPanel scoreBar() {
        JPanel scores = AtelierStyle.panel(new GridLayout(1, 3, 14, 0));
        scores.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, AtelierStyle.LINE),
                BorderFactory.createEmptyBorder(2, 12, 12, 12)));
        playerOneLabel.setIcon(AtelierStyle.chip(AtelierStyle.RED));
        playerOneLabel.setIconTextGap(8);
        playerTwoLabel.setIcon(AtelierStyle.chip(AtelierStyle.YELLOW));
        playerTwoLabel.setIconTextGap(8);
        playerTwoLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        scoreLabel.setHorizontalAlignment(SwingConstants.CENTER);
        scores.add(playerOneLabel);
        scores.add(scoreLabel);
        scores.add(playerTwoLabel);
        return scores;
    }

    private JPanel boardControls() {
        JPanel layout = AtelierStyle.panel(new BorderLayout(0, 5));
        JPanel buttons = AtelierStyle.panel(new GridLayout(1, 7, 5, 0));
        buttons.setBorder(BorderFactory.createEmptyBorder(0, AtelierBoard.INSET, 0, AtelierBoard.INSET));
        for (int column = 0; column < 7; column++) {
            final int index = column;
            JButton button = AtelierStyle.button(Integer.toString(column + 1), false);
            button.getAccessibleContext().setAccessibleName("Jouer colonne " + (column + 1));
            button.addActionListener(event -> play(index));
            columns[column] = button;
            buttons.add(button);
        }
        layout.add(buttons, BorderLayout.NORTH);
        layout.add(board, BorderLayout.CENTER);

        JPanel centered = new JPanel(null) {
            private static final long serialVersionUID = 1L;

            @Override public void doLayout() {
                int controls = buttons.getPreferredSize().height + 5;
                int heightAvailable = Math.max(0, getHeight() - controls);
                int width = Math.min(460, Math.min(getWidth(), heightAvailable * 7 / 6));
                int height = width * 6 / 7 + controls;
                layout.setBounds((getWidth() - width) / 2, Math.max(0, (getHeight() - height) / 2), width, height);
            }
        };
        centered.setOpaque(false);
        centered.add(layout);
        return centered;
    }

    private JPanel eventLog() {
        JPanel panel = new JPanel(new BorderLayout(0, 5));
        panel.setBackground(AtelierStyle.PANEL);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(AtelierStyle.LINE, 1, true),
                BorderFactory.createEmptyBorder(8, 11, 8, 11)));
        panel.add(AtelierStyle.label("Événements JMS", 13, true), BorderLayout.NORTH);
        eventsArea.setEditable(false);
        eventsArea.setLineWrap(true);
        eventsArea.setWrapStyleWord(true);
        eventsArea.setFont(AtelierStyle.font(12, false));
        eventsArea.setForeground(AtelierStyle.MUTED);
        eventsArea.setBackground(AtelierStyle.PANEL);
        eventsArea.getAccessibleContext().setAccessibleName("Événements JMS");
        JScrollPane scroll = new JScrollPane(eventsArea);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(AtelierStyle.PANEL);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private void connect() {
        welcomeMessage.setText("Connexion au serveur…");
        welcomeMessage.setForeground(AtelierStyle.MUTED);
        runRemote(() -> {
            Registry registry = LocateRegistry.getRegistry(host, port);
            GameService found = (GameService) registry.lookup("Puissance4");
            GameState initial = found.getState();
            JmsSubscriber listener = new JmsSubscriber(host, message -> SwingUtilities.invokeLater(() -> {
                if (closing) { return; }
                eventsArea.append(message + "\n");
                eventsArea.setCaretPosition(eventsArea.getDocument().getLength());
                requestRefresh();
            }));
            return new Connection(found, initial, listener);
        }, result -> {
            service = result.service;
            subscriber = result.subscriber;
            welcomeMessage.setText(" ");
            showState(result.state);
            nameField.requestFocusInWindow();
        });
    }

    private void join() {
        if (service == null) { connect(); return; }
        String name = nameField.getText().trim();
        if (name.isEmpty()) {
            showError("Saisis ton nom pour rejoindre la partie.");
            nameField.requestFocusInWindow();
            return;
        }
        GameMode mode = computerMode.isSelected() ? GameMode.COMPUTER : GameMode.FRIEND;
        eventsArea.setText("");
        welcomeMessage.setText(" ");
        runRemote(() -> service.join(name, mode), result -> {
            player = result;
            showState(result.getState());
        });
    }

    private void play(int column) {
        if (player == null) { return; }
        runRemote(() -> service.play(player.getToken(), column), this::showState);
    }

    private void nextRound() {
        if (player == null) { return; }
        runRemote(() -> service.nextRound(player.getToken()), this::showState);
    }

    private void leave() {
        if (player == null) { return; }
        runRemote(() -> service.leave(player.getToken()), this::showState);
    }

    private void closeConnection() {
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                try {
                    if (player != null) { service.leave(player.getToken()); }
                } finally {
                    if (subscriber != null) { subscriber.close(); }
                }
                return null;
            }

            @Override protected void done() { dispose(); }
        }.execute();
    }

    private void refresh() {
        if (service == null) { connect(); return; }
        runRemote(service::getState, this::showState);
    }

    private void requestRefresh() {
        if (busy) {
            pendingRefresh = true;
        } else {
            refresh();
        }
    }

    private <T> void runRemote(Callable<T> task, Consumer<T> onSuccess) {
        if (busy || closing) { return; }
        busy = true;
        updateButtons();
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return task.call(); }
            @Override protected void done() {
                busy = false;
                try {
                    onSuccess.accept(get());
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    if (!closing) { showError(error.getMessage()); }
                } catch (ExecutionException error) {
                    Throwable cause = error.getCause();
                    if (!closing) {
                        showError(cause.getMessage() == null ? cause.toString() : cause.getMessage());
                    }
                }
                if (closing) {
                    closeConnection();
                    return;
                }
                updateButtons();
                if (pendingRefresh) {
                    pendingRefresh = false;
                    refresh();
                }
            }
        }.execute();
    }

    private void showState(GameState current) {
        if (player != null && player.getState().getGameId() != current.getGameId()) {
            player = null;
            welcomeMessage.setForeground(AtelierStyle.MUTED);
            welcomeMessage.setText("La partie est terminée. Choisis un mode pour rejouer.");
        }
        state = current;
        board.showBoard(current.getBoard());
        String one = current.getPlayerOne() == null ? "Joueur rouge" : current.getPlayerOne();
        String two = current.getPlayerTwo() == null ? "Joueur jaune" : current.getPlayerTwo();
        playerOneLabel.setText(one);
        playerTwoLabel.setText(two);
        playerOneLabel.setToolTipText(one);
        playerTwoLabel.setToolTipText(two);
        scoreLabel.setText(current.getScoreOne() + " : " + current.getScoreTwo());
        String modeLabel = current.getMode() == GameMode.COMPUTER ? "Contre l’ordinateur" : "Avec un ami";
        roundLabel.setText("Manche " + current.getRound() + " · " + modeLabel);
        if (current.getStatus() == GameStatus.WAITING) {
            statusLabel.setText("En attente d’un ami");
        } else if (current.getStatus() == GameStatus.FINISHED) {
            statusLabel.setText(current.getWinner() == 0 ? "Match nul"
                    : (current.getWinner() == 1 ? one : two) + " remporte la manche");
        } else {
            statusLabel.setText((current.getCurrentPlayer() == 1 ? one : two) + " joue");
        }
        statusLabel.setToolTipText(statusLabel.getText());
        boolean inMatch = player != null;
        if (matchScreen.isVisible() != inMatch) {
            screenLayout.show(screens, inMatch ? MATCH : WELCOME);
            getRootPane().setDefaultButton(inMatch ? null : joinButton);
            if (!inMatch) { nameField.requestFocusInWindow(); }
        }
        updateButtons();
    }

    private void updateButtons() {
        boolean canJoin = !busy && service != null && player == null;
        friendMode.setEnabled(canJoin);
        computerMode.setEnabled(canJoin);
        nameField.setEditable(canJoin);
        joinButton.setEnabled(canJoin);
        retryButton.setVisible(!busy && service == null);
        refreshButton.setEnabled(!busy);
        leaveButton.setEnabled(!busy && player != null);
        nextButton.setEnabled(!busy && player != null && state != null
                && state.getStatus() == GameStatus.FINISHED);
        boolean myTurn = !busy && player != null && state != null
                && state.getStatus() == GameStatus.PLAYING
                && player.getPlayerNumber() == state.getCurrentPlayer();
        for (int column = 0; column < columns.length; column++) {
            columns[column].setEnabled(myTurn && !board.columnIsFull(column));
        }
    }

    private void showError(String message) {
        if (player == null) {
            welcomeMessage.setForeground(AtelierStyle.ERROR);
            welcomeMessage.setText(service == null ? "Démarre le serveur et ActiveMQ."
                    : message);
            welcomeMessage.setToolTipText(welcomeMessage.getText());
        } else {
            JOptionPane.showMessageDialog(this, message, "Action impossible", JOptionPane.WARNING_MESSAGE);
        }
    }

    private static final class Connection {
        private final GameService service;
        private final GameState state;
        private final JmsSubscriber subscriber;
        private Connection(GameService service, GameState state, JmsSubscriber subscriber) {
            this.service = service;
            this.state = state;
            this.subscriber = subscriber;
        }
    }

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 1099;
        SwingUtilities.invokeLater(() -> new GameClient(host, port).setVisible(true));
    }
}
