package codegen.ir.inst;

import codegen.ir.types.IntegerType;
import codegen.ir.values.Value;

// BinaryInst.java
public class BinaryInst extends Instruction {
    //enum尚未完成
    public enum OpCode { 
        ADD, SUB, MUL, SDIV, SREM,                    // 算术运算
        ICMP_SLT, ICMP_SGT, ICMP_SLE, ICMP_SGE,      // 比较运算
        ICMP_EQ, ICMP_NE,                             // 相等性比较
        AND, OR                                       // 逻辑运算
    }
    private final OpCode opcode;
    
    public BinaryInst(String name, OpCode opcode, Value op1, Value op2) {
        // 算术运算返回i32，比较运算返回i1
        super(BinaryInst.isCompare(opcode) ? new IntegerType(1) : new IntegerType(32), name);
        this.opcode = opcode;
        addOperand(op1);
        addOperand(op2);
    }
    // ... isCompare(opcode) 辅助方法 ...
    //尚未完成
    public static boolean isCompare(OpCode opcode) {
        //找出比较运算符
        return opcode == OpCode.ICMP_SGT || opcode == OpCode.ICMP_SLT || 
               opcode == OpCode.ICMP_SLE || opcode == OpCode.ICMP_SGE ||
               opcode == OpCode.ICMP_EQ || opcode == OpCode.ICMP_NE;
    }
    public OpCode getOpcode() { return opcode; }
    
    public Value getLeftOperand() { return getOperand(0); }
    public Value getRightOperand() { return getOperand(1); }
    
    @Override
    public String toString() {
        return getAsOperand() + " = " + getOpcodeString() + " " + 
               getOperandType().toString() + " " + 
               getLeftOperand().getAsOperand() + ", " + 
               getRightOperand().getAsOperand();
    }
    
    /**
     * 获取操作码的正确字符串表示
     */
    private String getOpcodeString() {
        switch (opcode) {
            case ADD: return "add";
            case SUB: return "sub";
            case MUL: return "mul";
            case SDIV: return "sdiv";
            case SREM: return "srem";
            case ICMP_SLT: return "icmp slt";
            case ICMP_SGT: return "icmp sgt";
            case ICMP_SLE: return "icmp sle";
            case ICMP_SGE: return "icmp sge";
            case ICMP_EQ: return "icmp eq";
            case ICMP_NE: return "icmp ne";
            case AND: return "and";
            case OR: return "or";
            default: return opcode.toString().toLowerCase();
        }
    }
    
    /**
     * 获取操作数的类型（比较指令使用操作数类型，而不是结果类型）
     */
    private codegen.ir.types.Type getOperandType() {
        if (isCompare(opcode)) {
            // 比较指令使用操作数的类型
            return getLeftOperand().getType();
        } else {
            // 算术指令使用结果类型
            return getType();
        }
    }
}