package codegen.ir.values;

import codegen.ir.types.FunctionType;

import java.util.ArrayList;
import java.util.List;

/**
 * Function - 函数，继承自 GlobalValue
 * 例如: define i32 @main() { ... }
 *      declare i32 @getint()
 */
public class Function extends GlobalValue {
    private final List<Argument> arguments = new ArrayList<>();
    private final List<BasicBlock> blocks = new ArrayList<>();
    private boolean isDeclaration = false; // 是否只是声明（没有函数体）
    
    public Function(FunctionType type, String name) {
        super(type, name);
    }
    
    public Function(FunctionType type, String name, LinkageType linkage) {
        super(type, name, linkage);
    }
    
    // 获取函数类型
    public FunctionType getFunctionType() {
        return (FunctionType) getType();
    }
    
    // 基本块管理
    public void addBasicBlock(BasicBlock bb) { 
        blocks.add(bb); 
        bb.setParent(this);
    }
    
    public List<BasicBlock> getBlocks() { return blocks; }
    public BasicBlock getEntryBlock() { return blocks.isEmpty() ? null : blocks.get(0); }
    
    // 参数管理
    public void addArgument(Argument arg) {
        arguments.add(arg);
    }
    
    public List<Argument> getArguments() { return arguments; }
    public Argument getArgument(int index) {
        return arguments.get(index);
    }
    
    public int getArgumentCount() { return arguments.size(); }
    
    // 函数属性
    public boolean isDeclaration() { return isDeclaration; }
    public void setDeclaration(boolean declaration) { this.isDeclaration = declaration; }
    
    public boolean hasBody() { return !blocks.isEmpty(); }
    
    // 返回类型
    public codegen.ir.types.Type getReturnType() {
        return getFunctionType().getReturnType();
    }
    
    // 参数类型列表
    public List<codegen.ir.types.Type> getParameterTypes() {
        return getFunctionType().getParamTypes();
    }
    
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        
        if (isDeclaration) {
            sb.append("declare ");
        } else {
            sb.append("define ");
        }
        
        // 添加链接类型（如果不是默认的外部链接）
        if (getLinkage() != LinkageType.EXTERNAL) {
            sb.append(getLinkage().name().toLowerCase()).append(" ");
        }
        
        // 返回类型
        sb.append(getReturnType().toString()).append(" ");
        
        // 函数名
        sb.append(getAsOperand()).append("(");
        
        // 参数列表
        for (int i = 0; i < arguments.size(); i++) {
            if (i > 0) sb.append(", ");
            Argument arg = arguments.get(i);
            sb.append(arg.getType().toString());
            if (!isDeclaration && arg.getName() != null && !arg.getName().isEmpty()) {
                sb.append(" ").append(arg.getAsOperand());
            }
        }
        
        sb.append(")");
        
        if (isDeclaration) {
            // 声明以分号结束
            sb.append(";");
        } else {
            // 定义包含函数体
            sb.append(" {");
            // 这里可以添加函数体的打印逻辑
            sb.append("\n  ; function body\n}");
        }
        
        return sb.toString();
    }
}