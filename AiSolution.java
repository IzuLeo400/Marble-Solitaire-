import javax.swing.*;
import java.awt.*;
import java.awt.geom.Line2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public class AiSolution extends JFrame {
    private static final int[][] BOARD_MAP = {
        {-1, -1,  0,  1,  2, -1, -1},
        {-1,  3,  4,  5,  6,  7, -1},
        { 8,  9, 10, 11, 12, 13, 14},
        {15, 16, 17, 18, 19, 20, 21},
        {22, 23, 24, 25, 26, 27, 28},
        {-1, 29, 30, 31, 32, 33, -1},
        {-1, -1, 34, 35, 36, -1, -1}
    };

    private static class Move {
        int from, over, to;
        long mask;     
        long toMask;   
        
        Move(int from, int over, int to) {
            this.from = from;
            this.over = over;
            this.to = to;
            this.mask = (1L << from) | (1L << over) | (1L << to);
            this.toMask = (1L << to);
        }
    }

    private static final List<Move> LEGAL_MOVES = new ArrayList<>();
    private static final HashSet<Long> failedStates = new HashSet<>();

    static {
        generateLegalMoves();
    }

    private enum RenderPhase {
        STATIC_CURRENT_STATE, 
        MID_JUMP_BLANK,       
        BACKTRACK_FAILURE     
    }

    private static volatile long currentBoardState;
    private static volatile long backtrackedPegsMask = 0L; 
    private static volatile Move activeMove = null;
    private static volatile RenderPhase currentPhase = RenderPhase.STATIC_CURRENT_STATE;

    private static volatile boolean stepRequested = false;
    private static volatile boolean autoRun = false;
    private static volatile int delayMs = 400; 

    private final BoardPanel boardPanel;

    public AiSolution() {
        setTitle("Peg Solitaire Advanced Visualizer");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        boardPanel = new BoardPanel();
        add(boardPanel, BorderLayout.CENTER);

        JPanel controlPanel = new JPanel();
        JButton nextBtn = new JButton("Next Step");
        JToggleButton autoBtn = new JToggleButton("Auto Run");
        JSlider speedSlider = new JSlider(10, 1000, 400);

        speedSlider.setBorder(BorderFactory.createTitledBorder("Delay (ms)"));
        speedSlider.addChangeListener(e -> delayMs = speedSlider.getValue());

        nextBtn.addActionListener(e -> {
            autoBtn.setSelected(false);
            autoRun = false;
            synchronized (BOARD_MAP) {
                stepRequested = true;
                BOARD_MAP.notifyAll();
            }
        });

        autoBtn.addActionListener(e -> {
            autoRun = autoBtn.isSelected();
            if (autoRun) {
                synchronized (BOARD_MAP) {
                    BOARD_MAP.notifyAll();
                }
            }
        });

        controlPanel.add(nextBtn);
        controlPanel.add(autoBtn);
        controlPanel.add(speedSlider);
        add(controlPanel, BorderLayout.SOUTH);

        setSize(550, 620);
        setLocationRelativeTo(null);
    }

    public static void main(String[] args) {
        currentBoardState = 0x1FFFFFFFFFL ^ (1L << 18);

        AiSolution app = new AiSolution();
        SwingUtilities.invokeLater(() -> app.setVisible(true));

        Thread aiThread = new Thread(() -> {
            boolean solved = tryNextStep(currentBoardState, 1, app);
            activeMove = null;
            currentPhase = RenderPhase.STATIC_CURRENT_STATE;
            app.boardPanel.repaint();
            JOptionPane.showMessageDialog(app, solved ? "Solution Reached!" : "No Solution Found.");
        });
        aiThread.setDaemon(true);
        aiThread.start();
    }

    public static boolean tryNextStep(long board, int target, AiSolution app) {
        currentBoardState = board;

        if (Long.bitCount(board) <= target) {
            currentPhase = RenderPhase.STATIC_CURRENT_STATE;
            app.boardPanel.repaint();
            waitForUiStep();
            return true;
        }

        if (failedStates.contains(board)) {
            return false;
        }

        for (int i = 0; i < LEGAL_MOVES.size(); i++) {
            Move move = LEGAL_MOVES.get(i);
            
            if ((board & move.mask) == (move.mask ^ move.toMask)) {
                backtrackedPegsMask = 0L; 
                activeMove = move;

                // --- PHASE 1: Display clean resting board before jump begins ---
                currentPhase = RenderPhase.STATIC_CURRENT_STATE;
                app.boardPanel.repaint();
                waitForUiStep();

                // --- PHASE 2: Display mid-jump clearance animation ---
                currentPhase = RenderPhase.MID_JUMP_BLANK;
                app.boardPanel.repaint();
                waitForUiStep();

                long nextBoard = board ^ move.mask; 
                currentBoardState = nextBoard;
                
                if (tryNextStep(nextBoard, target, app)) {
                    return true;
                }
                
                // --- BACKTRACK PHASE 1: Revert visually to the parent state cleanly before color changes ---
                backtrackedPegsMask = 0L; 
                activeMove = null; 
                currentBoardState = board; // Reset state back to parent snapshot
                currentPhase = RenderPhase.STATIC_CURRENT_STATE;
                app.boardPanel.repaint();
                waitForUiStep();

                // --- BACKTRACK PHASE 2: Flash the restored failure pegs red ---
                backtrackedPegsMask = move.mask ^ move.toMask; 
                currentPhase = RenderPhase.BACKTRACK_FAILURE;
                app.boardPanel.repaint();
                waitForUiStep();
            }
        }

        failedStates.add(board);
        return false;
    }

    private static void waitForUiStep() {
        synchronized (BOARD_MAP) {
            while (!stepRequested && !autoRun) {
                try {
                    BOARD_MAP.wait();
                } catch (InterruptedException ignored) {}
            }
            stepRequested = false; 
        }
        if (autoRun && delayMs > 0) {
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException ignored) {}
        }
    }

    private static void generateLegalMoves() {
        int[][] directions = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}}; 
        for (int r = 0; r < 7; r++) {
            for (int c = 0; c < 7; c++) {
                int fromIdx = BOARD_MAP[r][c];
                if (fromIdx == -1) continue;

                for (int[] d : directions) {
                    int rowChange = d[0];
                    int colChange = d[1];

                    int r1 = r + rowChange,     c1 = c + colChange;
                    int r2 = r + 2 * rowChange, c2 = c + 2 * colChange;

                    if (r2 >= 0 && r2 < 7 && c2 >= 0 && c2 < 7) {
                        int overIdx = BOARD_MAP[r1][c1];
                        int toIdx = BOARD_MAP[r2][c2];

                        if (overIdx != -1 && toIdx != -1) {
                            LEGAL_MOVES.add(new Move(fromIdx, overIdx, toIdx));
                        }
                    }
                }
            }
        }
    }

    private static class BoardPanel extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int size = Math.min(getWidth(), getHeight()) / 7;
            long board = currentBoardState;
            long backtracked = backtrackedPegsMask;
            Move move = activeMove;

            int[] centerX = new int[37];
            int[] centerY = new int[37];

            for (int r = 0; r < 7; r++) {
                for (int c = 0; c < 7; c++) {
                    int bitIdx = BOARD_MAP[r][c];
                    if (bitIdx == -1) continue;

                    int x = c * size + (getWidth() - size * 7) / 2;
                    int y = r * size + (getHeight() - size * 7) / 2;

                    centerX[bitIdx] = x + size / 2;
                    centerY[bitIdx] = y + size / 2;

                    g2.setColor(Color.LIGHT_GRAY);
                    g2.fillOval(x + 4, y + 4, size - 8, size - 8);

                    long hasPeg = (board >> bitIdx) & 1L;
                    long wasRestored = (backtracked >> bitIdx) & 1L;

                    if (currentPhase == RenderPhase.STATIC_CURRENT_STATE) {
                        if (hasPeg == 1) {
                            g2.setColor(new Color(52, 73, 94)); 
                        } else {
                            g2.setColor(Color.WHITE);
                        }
                    } else if (currentPhase == RenderPhase.MID_JUMP_BLANK && move != null && (bitIdx == move.from || bitIdx == move.over || bitIdx == move.to)) {
                        if (bitIdx == move.to) {
                            g2.setColor(new Color(46, 204, 113)); 
                        } else {
                            g2.setColor(Color.WHITE); 
                        }
                    } else if (currentPhase == RenderPhase.BACKTRACK_FAILURE && wasRestored == 1) {
                        g2.setColor(new Color(231, 76, 60));  
                    } else if (hasPeg == 1) {
                        g2.setColor(new Color(52, 73, 94));   
                    } else {
                        g2.setColor(Color.WHITE);             
                    }

                    g2.fillOval(x + 8, y + 8, size - 16, size - 16);
                    g2.setColor(Color.DARK_GRAY);
                    g2.drawOval(x + 8, y + 8, size - 16, size - 16);
                }
            }

            if (move != null && currentPhase == RenderPhase.MID_JUMP_BLANK) {
                int x1 = centerX[move.from];
                int y1 = centerY[move.from];
                int x2 = centerX[move.to];
                int y2 = centerY[move.to];

                g2.setColor(new Color(46, 204, 113));
                g2.setStroke(new BasicStroke(4.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(new Line2D.Float(x1, y1, x2, y2));

                double angle = Math.atan2(y2 - y1, x2 - x1);
                int arrowLength = size / 4;
                int ax1 = (int) (x2 - arrowLength * Math.cos(angle - Math.PI / 6));
                int ay1 = (int) (y2 - arrowLength * Math.sin(angle - Math.PI / 6));
                int ax2 = (int) (x2 - arrowLength * Math.cos(angle + Math.PI / 6));
                int ay2 = (int) (y2 - arrowLength * Math.sin(angle + Math.PI / 6));

                int[] xPoints = {x2, ax1, ax2};
                int[] yPoints = {y2, ay1, ay2};
                g2.fillPolygon(xPoints, yPoints, 3);
            }
        }
    }
}
