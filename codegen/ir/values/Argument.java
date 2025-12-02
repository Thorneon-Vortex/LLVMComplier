package codegen.ir.values;

import codegen.ir.types.Type;

/**
 * Argument - 函数参数，也是一个Value
 * 例如: i32 %argc, i8** %argv
 */
public class Argument extends Value {
    private Function parent; // 所属的函数
    private int argNo;       // 参数编号
    
    public Argument(Type type, String name) {
        super(type, name);
        this.parent = null;
        this.argNo = 0;
    }
    
    public Argument(Type type, String name, Function parent, int argNo) {
        super(type, name);
        this.parent = parent;
        this.argNo = argNo;
    }
    
    public Function getParent() { return parent; }
    public void setParent(Function parent) { this.parent = parent; }
    
    public int getArgNo() { return argNo; }
    public void setArgNo(int argNo) { this.argNo = argNo; }
    
    @Override
    public String getAsOperand() {
        if (getName() != null && !getName().isEmpty()) {
            return "%" + getName();
        }
        return "%arg" + argNo;
    }
}