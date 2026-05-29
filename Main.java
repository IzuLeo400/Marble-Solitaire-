public class Main
{
    private static int[][] board = {{-1, -1, 1, 1, 1, -1, -1}, 
                                    {-1,  1, 1, 1, 1,  1, -1},
                                    { 1,  1, 1, 1, 1,  1,  1},
                                    { 1,  1, 1, 0, 1,  1,  1},
                                    { 1,  1, 1, 1, 1,  1,  1},
                                    {-1,  1, 1, 1, 1,  1, -1},   
                                    {-1, -1, 1, 1, 1, -1, -1}};
    //                                right   up      left     down
    private static int[][] offset = {{0, 1}, {1, 0}, {0, -1}, {-1, 0}};

    public static void main(String[] args)
    {
        tryNextStep(1);
        printBoard();
    }

    public static void printBoard()
    {
        for (int i = 0; i < board.length; i++)
        {
            for (int j = 0; j < board[0].length; j++)
            {
                if (board[i][j] == -1)
                {
                    System.out.print("  ");
                }
                else
                {
                    System.out.print(board[i][j] +  " ");
                }
            }
            System.out.println("");
        }
    }

    public static int countBoard()
    {
        int count = 0;
        for (int i = 0; i < board.length; i++)
        {
            for (int j = 0; j < board[0].length; j++)
            {
                if (board[i][j] == 1)
                {
                    count++;
                }
            }
        }
        return count;
    }

    public static boolean tryNextStep(int target)
    {
        if (countBoard() <= target)
        {
            return true;
        }
        for (int i = 0; i < board.length; i++)
        {
            for (int j = 0; j < board[0].length; j++)
            {
                if (board[i][j] == 1)
                {
                    int[] loc = {i, j};
                    boolean[] jumps = possibleJumps(loc);
                    for (int d = 0; d < offset.length; d++)
                    {
                        if (jumps[d])
                        {
                            jump(loc, d);
                            if (tryNextStep(target))
                            {
                                return true;
                            }
                            undoJump(loc, d);
                        }
                    }
                }
            }
        }
        return false;
    }

    public static void jump(int[] loc, int dir)
    {
        board[loc[0]][loc[1]] = 0;
        board[loc[0] + offset[dir][0]][loc[1] + offset[dir][1]] = 0;
        board[loc[0] + 2*offset[dir][0]][loc[1] + 2*offset[dir][1]] = 1;
    }

    public static void undoJump(int[] loc, int dir)
    {
        board[loc[0]][loc[1]] = 1;
        board[loc[0] + offset[dir][0]][loc[1] + offset[dir][1]] = 1;
        board[loc[0] + 2*offset[dir][0]][loc[1] + 2*offset[dir][1]] = 0;
    }

    public static boolean[] possibleJumps(int[] loc)
    {
        //                      right  up     left   down
        boolean[] directions = {false, false, false, false};
        
        for (int d = 0; d < offset.length; d++)
        {
            directions[d] = checkJump(loc, offset[d]);
        }
        return directions;
    }

    public static boolean checkJump(int[] loc, int[] offset)
    {
        try{
            if (board[loc[0] + offset[0]][loc[1] + offset[1]] == 1)
            {
                if (board[loc[0] + 2*offset[0]][loc[1] + 2*offset[1]] == 0)
                {
                    return true;
                }
            }
        }
        catch(ArrayIndexOutOfBoundsException  e)
        {
            return false;
        }
        return false;
    }
}