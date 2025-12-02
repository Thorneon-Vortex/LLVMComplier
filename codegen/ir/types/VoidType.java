package codegen.ir.types;

public class VoidType extends Type {
    @Override
    public String toString() { return "void"; }
    
    @Override
    public boolean equals(Object obj) {
        return obj instanceof VoidType;
    }
    
    @Override
    public int hashCode() {
        return VoidType.class.hashCode();
    }
}