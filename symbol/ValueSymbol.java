package symbol;


import java.util.List;

// 变量/常量/形参 符号
public class ValueSymbol extends Symbol {

    private Integer constantValue;
    private List<Integer> constantValueList;

    public ValueSymbol(String name, String typeName, int scopeId) {
        super(name, typeName, scopeId);
        constantValue = null;
        constantValueList = null;
    }

    public ValueSymbol(String name, String typeName, int scopeId, Integer constantValue) {
        super(name, typeName, scopeId);
        this.constantValue = constantValue;
        constantValueList = null;
    }

    public ValueSymbol(String name, String typeName, int scopeId,List<Integer> constantValueList) {
        super(name, typeName, scopeId);
        this.constantValue = null;
        this.constantValueList = constantValueList;
    }

    public String getTypeName() {
        return super.getTypeName();
    }

    public boolean isConstant() {
        return getTypeName().contains("Const");
    }
    // 可能还需要存储维度信息
    public Integer getConstantValue() {
        return constantValue;
    }

    public Integer getConstArrayElement(int index) {
        if (constantValueList == null) {
            return null;
        }
        if (constantValueList.size() <= index) {
            System.out.println("Index out of bounds!");
            return null;
        }
        return constantValueList.get(index);
    }

    //有可能一开始没有赋值，后续才赋值
    public void setConstantValue(Integer constantValue) {
        this.constantValue = constantValue;
    }
    // constructor...
}