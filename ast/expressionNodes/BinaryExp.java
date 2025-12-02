package ast.expressionNodes;// ast/BinaryExp.java
import ast.Expression;
import frontend.Token;
import frontend.TokenType;

/**
 * 对应文法: MulExp, AddExp, RelExp, EqExp, LAndExp, LOrExp
 * 如: a + b, a > b, a && b
 */
public class BinaryExp extends Expression {
    public final Expression left;
    public final Token op; // +, -, *, /, %, <, >, <=, >=, ==, !=, &&, ||
    public final Expression right;

    public BinaryExp(Expression left, Token op, Expression right) {
        super(op.lineNum());
        this.left = left;
        this.op = op;
        this.right = right;
    }

    private boolean canCaculate() {
        return op.type() == TokenType.PLUS || op.type() == TokenType.MINU
                || op.type() == TokenType.MULT || op.type() == TokenType.DIV;
    }

//    public int caculate() {
//        //根据语法树计算，保证叶子节点都是NumberLieral
//        //第一个位置装值，第二个装是否是常量或者数字
//    }
}