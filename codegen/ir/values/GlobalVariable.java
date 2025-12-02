package codegen.ir.values;

import codegen.ir.types.PointerType;
import codegen.ir.types.Type;

/**
 * GlobalVariable - 全局变量
 * 例如: @global_var = global i32 42
 *      @global_array = global [10 x i32] zeroinitializer
 */
public class GlobalVariable extends GlobalValue {
    private Constant initializer;  // 初始化值
    private boolean isConstant;    // 是否为常量
    
    public GlobalVariable(Type valueType, String name) {
        // 全局变量的类型是指向其值类型的指针
        super(new PointerType(valueType), name);
        this.initializer = null;
        this.isConstant = false;
    }
    
    public GlobalVariable(Type valueType, String name, Constant initializer) {
        super(new PointerType(valueType), name);
        this.initializer = initializer;
        this.isConstant = false;
    }
    
    public GlobalVariable(Type valueType, String name, Constant initializer, boolean isConstant) {
        super(new PointerType(valueType), name);
        this.initializer = initializer;
        this.isConstant = isConstant;
    }
    
    public GlobalVariable(Type valueType, String name, Constant initializer, 
                         boolean isConstant, LinkageType linkage) {
        super(new PointerType(valueType), name, linkage);
        this.initializer = initializer;
        this.isConstant = isConstant;
    }
    
    // 获取值类型（去掉指针包装）
    public Type getValueType() {
        return ((PointerType) getType()).getElementType();
    }
    
    public Constant getInitializer() { return initializer; }
    public void setInitializer(Constant initializer) { this.initializer = initializer; }
    
    public boolean isConstant() { return isConstant; }
    public void setConstant(boolean constant) { this.isConstant = constant; }
    
    public boolean hasInitializer() { return initializer != null; }
    
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(getAsOperand()).append(" = ");
        
        // 添加链接类型（如果不是默认的外部链接）
        if (getLinkage() != LinkageType.EXTERNAL) {
            sb.append(getLinkage().name().toLowerCase()).append(" ");
        }
        
        // 添加 global 或 constant 关键字
        if (isConstant) {
            sb.append("constant ");
        } else {
            sb.append("global ");
        }
        
        // 添加类型
        sb.append(getValueType().toString());
        
        // 添加初始化值
        if (hasInitializer()) {
            sb.append(" ").append(initializer.toString());
        } else {
            sb.append(" undef");
        }
        
        return sb.toString();
    }
}
