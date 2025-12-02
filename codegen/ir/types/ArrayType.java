package codegen.ir.types;

import java.util.Objects;

public class ArrayType extends Type {
    private final int size;
    private final Type elementType;

    public ArrayType(int size, Type elementType) {
        this.size = size;
        this.elementType = elementType;
    }

    public int getSize() { return size; }
    public Type getElementType() { return elementType; }

    // 例如: new ArrayType(10, new IntegerType(32)) -> "[10 x i32]"
    @Override
    public String toString() { return "[" + size + " x " + elementType.toString() + "]"; }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        ArrayType arrayType = (ArrayType) obj;
        return size == arrayType.size && Objects.equals(elementType, arrayType.elementType);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(size, elementType);
    }
}