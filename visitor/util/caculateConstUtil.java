package visitor.util;

import ast.Expression;
import ast.expressionNodes.BinaryExp;
import ast.expressionNodes.LVal;
import ast.expressionNodes.NumberLiteral;
import ast.expressionNodes.UnaryExp;
import frontend.Token;
import symbol.Symbol;
import symbol.SymbolTable;
import symbol.ValueSymbol;

public class caculateConstUtil {
    //私有化构造器

    private caculateConstUtil() {
        throw new AssertionError("This is a utility class and cannot be instantiated");
    }

    public static Integer computeConstantValue(Expression exp, SymbolTable symbolTable) {
        if (exp == null) return null;

        if (exp instanceof NumberLiteral) {
            NumberLiteral num = (NumberLiteral) exp;
            return num.getValue();
        }

        if (exp instanceof LVal) {
            LVal lval = (LVal) exp;
            String varName = lval.ident.value();
            Symbol symbol = symbolTable.lookupSymbol(varName);
            
            if (symbol instanceof ValueSymbol) {
                ValueSymbol value = (ValueSymbol) symbol;

                if (value.isConstant()) {
                    if (lval.exp == null) {
                        // 简单的const变量访问：const int a = 2; 使用a
                        return value.getConstantValue();
                    } else {
                        // const数组访问：const int b[3] = {1,2,3}; 使用b[1]
                        Integer index = computeConstantValue(lval.exp, symbolTable);
                        if (index != null) {
                            return value.getConstArrayElement(index);
                        }
                    }
                } else {
                    // 非const数组访问（仅当初始化时）
                    Integer index = computeConstantValue(lval.exp, symbolTable);
                    if (index != null) {
                        return value.getConstArrayElement(index);
                    }
                }
            }
            return null;
        }

        if (exp instanceof BinaryExp) {
            BinaryExp bexp = (BinaryExp) exp;
            Integer left = computeConstantValue(bexp.left, symbolTable);
            Integer right = computeConstantValue(bexp.right, symbolTable);

            if (left != null && right != null) {
                return evaluateBinaryOperation(bexp.op, left, right);
            }
        }

        if (exp instanceof UnaryExp) {
            // 一元表达式
            UnaryExp unaryExp = (UnaryExp) exp;
            Integer operand = computeConstantValue(unaryExp.operand, symbolTable);

            if (operand != null) {
                return evaluateUnaryOperation(unaryExp.op, operand);
            }
            return null;
        }
        return null;
    }

    private static Integer evaluateUnaryOperation(Token operator, Integer operand) {
        switch (operator.type()) {
            case PLUS:  return operand;
            case MINU:  return -operand;
            case NOT:   return operand == 0 ? 1 : 0;
            default:    return null;
        }
    }

    private static Integer evaluateBinaryOperation(Token operator, int left, int right) {
        switch (operator.type()) {
            case PLUS:
                return left + right;
            case MINU:
                return left - right;
            case MULT:
                return left * right;
            case DIV:
                return right != 0 ? left / right : null; // 除零检查
            case MOD:
                return right != 0 ? left % right : null;
            case LSS:
                return left < right ? 1 : 0;
            case LEQ:
                return left <= right ? 1 : 0;
            case GRE:
                return left > right ? 1 : 0;
            case GEQ:
                return left >= right ? 1 : 0;
            case EQL:
                return left == right ? 1 : 0;
            case NEQ:
                return left != right ? 1 : 0;
            case AND:
                return (left != 0 && right != 0) ? 1 : 0;
            case OR:
                return (left != 0 || right != 0) ? 1 : 0;
            default:
                return null;
        }
    }
}
