package codegen.ir.inst;

import codegen.ir.values.Value;

/**
 * ZExtInst - 零扩展指令
 * 例如: %result = zext i1 %cond to i32
 */
public class ZExtInst extends Instruction {
    
    public ZExtInst(String name, Value value, codegen.ir.types.Type destType) {
        super(destType, name);
        addOperand(value);
    }
    
    public Value getValue() {
        return getOperand(0);
    }
    
    @Override
    public String toString() {
        Value value = getValue();
        return getAsOperand() + " = zext " + 
               value.getType().toString() + " " + value.getAsOperand() + 
               " to " + getType().toString();
    }
}
