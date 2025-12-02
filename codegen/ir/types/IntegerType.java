package codegen.ir.types;

import java.util.Objects;

public class IntegerType extends Type {
    private final int bits;

    public IntegerType(int bits) { this.bits = bits; }

    public int getBits() { return bits; }

    // 例如: new IntegerType(32) -> "i32"
    //       new IntegerType(1)  -> "i1" (用于布尔值)
    @Override
    public String toString() { return "i" + bits; }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        IntegerType that = (IntegerType) obj;
        return bits == that.bits;
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(bits);
    }
}