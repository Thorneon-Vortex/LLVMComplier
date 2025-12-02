package codegen.ir.values;

import codegen.ir.types.Type;

/**
 * GlobalValue - 全局值的抽象基类
 * 包括全局变量、函数等在模块级别定义的值
 */
public abstract class GlobalValue extends Value {
    
    public enum LinkageType {
        EXTERNAL,           // 外部链接
        INTERNAL,           // 内部链接
        PRIVATE,            // 私有链接
        WEAK,               // 弱链接
        COMMON              // 通用链接
    }
    
    private LinkageType linkage;
    
    public GlobalValue(Type type, String name) {
        super(type, name);
        this.linkage = LinkageType.EXTERNAL; // 默认外部链接
    }
    
    public GlobalValue(Type type, String name, LinkageType linkage) {
        super(type, name);
        this.linkage = linkage;
    }
    
    public LinkageType getLinkage() { return linkage; }
    public void setLinkage(LinkageType linkage) { this.linkage = linkage; }
    
    // 全局值的操作数表示不需要 % 前缀
    @Override
    public String getAsOperand() {
        return "@" + getName();
    }
    
    // 判断是否有外部链接
    public boolean hasExternalLinkage() {
        return linkage == LinkageType.EXTERNAL;
    }
    
    // 判断是否有内部链接
    public boolean hasInternalLinkage() {
        return linkage == LinkageType.INTERNAL || linkage == LinkageType.PRIVATE;
    }
}
