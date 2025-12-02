package codegen.ir;
import codegen.ir.values.Function;
import codegen.ir.values.GlobalVariable;
import codegen.ir.values.GlobalValue;

import java.util.ArrayList;
import java.util.List;

/**
 * Module - 编译单元，对应一个 .ll 文件
 * 包含全局变量、函数声明和定义
 */
public class Module {
    private String name;
    private final List<GlobalVariable> globalVariables = new ArrayList<>();
    private final List<Function> functions = new ArrayList<>();

    public Module(String name) { this.name = name; }
    
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    
    // 全局变量管理
    public void addGlobalVariable(GlobalVariable globalVar) { 
        globalVariables.add(globalVar); 
    }
    
    public List<GlobalVariable> getGlobalVariables() { return globalVariables; }
    
    public GlobalVariable getGlobalVariable(String name) {
        for (GlobalVariable gv : globalVariables) {
            if (gv.getName().equals(name)) {
                return gv;
            }
        }
        return null;
    }
    
    // 函数管理
    public void addFunction(Function func) { functions.add(func); }
    public List<Function> getFunctions() { return functions; }
    
    public Function getFunction(String name) {
        for (Function func : functions) {
            if (func.getName().equals(name)) {
                return func;
            }
        }
        return null;
    }
    
    // 获取所有全局值
    public List<GlobalValue> getAllGlobalValues() {
        List<GlobalValue> globals = new ArrayList<>();
        globals.addAll(globalVariables);
        globals.addAll(functions);
        return globals;
    }
    
    // 检查是否为空模块
    public boolean isEmpty() {
        return globalVariables.isEmpty() && functions.isEmpty();
    }
    
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("; ModuleID = '").append(name).append("'\n\n");
        
        // 打印全局变量
        if (!globalVariables.isEmpty()) {
            sb.append("; Global variables\n");
            for (GlobalVariable gv : globalVariables) {
                sb.append(gv.toString()).append("\n");
            }
            sb.append("\n");
        }
        
        // 打印函数
        if (!functions.isEmpty()) {
            sb.append("; Functions\n");
            for (Function func : functions) {
                sb.append(func.toString()).append("\n\n");
            }
        }
        
        return sb.toString();
    }
}