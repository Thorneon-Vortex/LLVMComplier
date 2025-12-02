package codegen.ir.values;

import codegen.ir.types.Type;

/**
 * UndefValue - 未定义值
 * 用于表示未初始化的值，例如: undef
 */
public class UndefValue extends Constant {
    
    public UndefValue(Type type) {
        super(type);
    }
    
    @Override
    public String getAsOperand() {
        return "undef";
    }
    
    @Override
    public String toString() {
        return getType().toString() + " undef";
    }
    
    // 单例模式 - 为每种类型缓存一个 UndefValue 实例
    private static final java.util.Map<Type, UndefValue> instances = new java.util.HashMap<>();
    
    public static UndefValue get(Type type) {
        return instances.computeIfAbsent(type, UndefValue::new);
    }
}
