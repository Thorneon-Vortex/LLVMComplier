package codegen.ir.values;

import codegen.ir.types.ArrayType;
import codegen.ir.types.Type;

import java.util.ArrayList;
import java.util.List;

/**
 * ConstantArray - 常量数组
 * 例如: [3 x i32] [i32 1, i32 2, i32 3]
 *      [2 x i32] zeroinitializer
 */
public class ConstantArray extends Constant {
    private final List<Constant> elements;
    
    public ConstantArray(ArrayType type, List<Constant> elements) {
        super(type);
        this.elements = new ArrayList<>(elements);
        
        // 验证元素数量和类型
        if (elements.size() != type.getSize()) {
            throw new IllegalArgumentException("Array size mismatch");
        }
        
        Type elementType = type.getElementType();
        for (Constant element : elements) {
            if (!element.getType().equals(elementType)) {
                throw new IllegalArgumentException("Element type mismatch");
            }
        }
    }
    
    public List<Constant> getElements() { return new ArrayList<>(elements); }
    public Constant getElement(int index) { return elements.get(index); }
    public int getNumElements() { return elements.size(); }
    
    public ArrayType getArrayType() { return (ArrayType) getType(); }
    
    @Override
    public String getAsOperand() {
        return toString();
    }
    
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("[");
        
        for (int i = 0; i < elements.size(); i++) {
            if (i > 0) sb.append(", ");
            Constant element = elements.get(i);
            sb.append(element.getType().toString()).append(" ");
            sb.append(element.getAsOperand());
        }
        
        sb.append("]");
        return sb.toString();
    }
    
    // 创建零初始化数组
    public static ConstantArray getZeroInitializer(ArrayType arrayType) {
        List<Constant> zeros = new ArrayList<>();
        Type elementType = arrayType.getElementType();
        
        for (int i = 0; i < arrayType.getSize(); i++) {
            if (elementType instanceof codegen.ir.types.IntegerType) {
                // 创建与数组元素类型匹配的零常量
                codegen.ir.types.IntegerType intType = (codegen.ir.types.IntegerType) elementType;
                zeros.add(new ConstantInt(0, intType));
            } else {
                // 可以扩展支持其他类型的零值
                throw new UnsupportedOperationException("Unsupported element type for zero initializer");
            }
        }
        
        return new ConstantArray(arrayType, zeros);
    }
}
