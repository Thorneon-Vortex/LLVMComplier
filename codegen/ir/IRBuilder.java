package codegen.ir;

import codegen.ir.inst.*;
import codegen.ir.types.*;
import codegen.ir.values.*;

import java.util.List;
import java.util.Map;
import java.util.HashMap;

/**
 * IRBuilder - IR 构建器工具类，提供便捷的 IR 构建方法
 */
public class IRBuilder {
    private BasicBlock currentBlock;
    private int tempCounter = 0;
    
    // 新增：变量名管理
    private Map<String, Integer> variableCounters = new HashMap<>();
    
    public IRBuilder() {}
    
    public IRBuilder(BasicBlock block) {
        this.currentBlock = block;
    }
    
    public void setInsertPoint(BasicBlock block) {
        this.currentBlock = block;
    }
    
    public BasicBlock getCurrentBlock() {
        return currentBlock;
    }
    
    // 生成临时变量名
    private String genTempName() {
        return "t" + (tempCounter++);
    }
    
    // 新增：生成唯一变量名
    public String getUniqueVariableName(String baseName) {
        int count = variableCounters.getOrDefault(baseName, 0);
        variableCounters.put(baseName, count + 1);
        if (count == 0) {
            return baseName; // 第一次使用原名
        } else {
            return baseName + "." + count; // 后续使用带编号的名称
        }
    }
    
    // 新增：重置变量计数器（用于新函数）
    public void resetVariableCounters() {
        variableCounters.clear();
    }
    
    // 创建基本类型
    public IntegerType getInt32Type() { return new IntegerType(32); }
    public IntegerType getInt8Type() { return new IntegerType(8); }
    public IntegerType getInt1Type() { return new IntegerType(1); }
    public VoidType getVoidType() { return new VoidType(); }
    public PointerType getPointerType(Type elementType) { return new PointerType(elementType); }
    public ArrayType getArrayType(int size, Type elementType) { return new ArrayType(size, elementType); }
    
    // 创建常量
    public ConstantInt getInt32(int value) { return new ConstantInt(value); }
    public ConstantArray getConstantArray(ArrayType type, List<Constant> elements) { 
        return new ConstantArray(type, elements); 
    }
    public ConstantArray getZeroArray(ArrayType type) { 
        return ConstantArray.getZeroInitializer(type); 
    }
    public UndefValue getUndef(Type type) { return UndefValue.get(type); }
    
    // 创建全局变量
    public GlobalVariable createGlobalVariable(Type valueType, String name) {
        return new GlobalVariable(valueType, name);
    }
    
    public GlobalVariable createGlobalVariable(Type valueType, String name, Constant initializer) {
        return new GlobalVariable(valueType, name, initializer);
    }
    
    public GlobalVariable createGlobalVariable(Type valueType, String name, Constant initializer, boolean isConstant) {
        return new GlobalVariable(valueType, name, initializer, isConstant);
    }
    
    // 创建指令并插入到当前基本块
    private void insertInstruction(Instruction inst) {
        if (currentBlock != null) {
            currentBlock.addInstruction(inst);
        }
    }
    
    // Alloca 指令
    public AllocaInst createAlloca(Type type, String name) {
        AllocaInst inst = new AllocaInst(name != null ? name : genTempName(), type);
        insertInstruction(inst);
        return inst;
    }
    
    public AllocaInst createAlloca(Type type) {
        return createAlloca(type, null);
    }
    
    // Store 指令
    public StoreInst createStore(Value value, Value pointer) {
        StoreInst inst = new StoreInst(value, pointer);
        insertInstruction(inst);
        return inst;
    }
    
    // Load 指令
    public LoadInst createLoad(Value pointer, String name) {
        LoadInst inst = new LoadInst(name != null ? name : genTempName(), pointer);
        insertInstruction(inst);
        return inst;
    }
    
    public LoadInst createLoad(Value pointer) {
        return createLoad(pointer, null);
    }
    
    // 二元运算指令
    public BinaryInst createAdd(Value left, Value right, String name) {
        BinaryInst inst = new BinaryInst(name != null ? name : genTempName(), 
                                       BinaryInst.OpCode.ADD, left, right);
        insertInstruction(inst);
        return inst;
    }
    
    public BinaryInst createAdd(Value left, Value right) {
        return createAdd(left, right, null);
    }
    
    public BinaryInst createSub(Value left, Value right, String name) {
        BinaryInst inst = new BinaryInst(name != null ? name : genTempName(), 
                                       BinaryInst.OpCode.SUB, left, right);
        insertInstruction(inst);
        return inst;
    }
    
    public BinaryInst createSub(Value left, Value right) {
        return createSub(left, right, null);
    }
    
    public BinaryInst createMul(Value left, Value right, String name) {
        BinaryInst inst = new BinaryInst(name != null ? name : genTempName(), 
                                       BinaryInst.OpCode.MUL, left, right);
        insertInstruction(inst);
        return inst;
    }
    
    public BinaryInst createMul(Value left, Value right) {
        return createMul(left, right, null);
    }
    
    public BinaryInst createICmpSLT(Value left, Value right, String name) {
        BinaryInst inst = new BinaryInst(name != null ? name : genTempName(), 
                                       BinaryInst.OpCode.ICMP_SLT, left, right);
        insertInstruction(inst);
        return inst;
    }
    
    public BinaryInst createICmpSLT(Value left, Value right) {
        return createICmpSLT(left, right, null);
    }
    
    // 添加更多比较和运算指令
    public BinaryInst createSDiv(Value left, Value right, String name) {
        BinaryInst inst = new BinaryInst(name != null ? name : genTempName(), 
                                       BinaryInst.OpCode.SDIV, left, right);
        insertInstruction(inst);
        return inst;
    }
    
    public BinaryInst createSDiv(Value left, Value right) {
        return createSDiv(left, right, null);
    }
    
    public BinaryInst createSRem(Value left, Value right, String name) {
        BinaryInst inst = new BinaryInst(name != null ? name : genTempName(), 
                                       BinaryInst.OpCode.SREM, left, right);
        insertInstruction(inst);
        return inst;
    }
    
    public BinaryInst createSRem(Value left, Value right) {
        return createSRem(left, right, null);
    }
    
    public BinaryInst createICmpSGT(Value left, Value right, String name) {
        BinaryInst inst = new BinaryInst(name != null ? name : genTempName(), 
                                       BinaryInst.OpCode.ICMP_SGT, left, right);
        insertInstruction(inst);
        return inst;
    }
    
    public BinaryInst createICmpSGT(Value left, Value right) {
        return createICmpSGT(left, right, null);
    }
    
    // 更多比较指令
    public BinaryInst createICmpSLE(Value left, Value right, String name) {
        BinaryInst inst = new BinaryInst(name != null ? name : genTempName(), 
                                       BinaryInst.OpCode.ICMP_SLE, left, right);
        insertInstruction(inst);
        return inst;
    }
    
    public BinaryInst createICmpSLE(Value left, Value right) {
        return createICmpSLE(left, right, null);
    }
    
    public BinaryInst createICmpSGE(Value left, Value right, String name) {
        BinaryInst inst = new BinaryInst(name != null ? name : genTempName(), 
                                       BinaryInst.OpCode.ICMP_SGE, left, right);
        insertInstruction(inst);
        return inst;
    }
    
    public BinaryInst createICmpSGE(Value left, Value right) {
        return createICmpSGE(left, right, null);
    }
    
    public BinaryInst createICmpEQ(Value left, Value right, String name) {
        BinaryInst inst = new BinaryInst(name != null ? name : genTempName(), 
                                       BinaryInst.OpCode.ICMP_EQ, left, right);
        insertInstruction(inst);
        return inst;
    }
    
    public BinaryInst createICmpEQ(Value left, Value right) {
        return createICmpEQ(left, right, null);
    }
    
    public BinaryInst createICmpNE(Value left, Value right, String name) {
        BinaryInst inst = new BinaryInst(name != null ? name : genTempName(), 
                                       BinaryInst.OpCode.ICMP_NE, left, right);
        insertInstruction(inst);
        return inst;
    }
    
    public BinaryInst createICmpNE(Value left, Value right) {
        return createICmpNE(left, right, null);
    }
    
    // GEP 指令
    public GetElementPtrInst createGEP(Value basePtr, List<Value> indices, String name) {
        GetElementPtrInst inst = new GetElementPtrInst(name != null ? name : genTempName(), 
                                                     basePtr, indices);
        insertInstruction(inst);
        return inst;
    }
    
    public GetElementPtrInst createGEP(Value basePtr, List<Value> indices) {
        return createGEP(basePtr, indices, null);
    }
    
    // Call 指令
    public CallInst createCall(Function callee, List<Value> args, String name) {
        // 对于 void 函数，不生成临时变量名
        if (callee.getReturnType() instanceof VoidType) {
            CallInst inst = new CallInst("", callee, args);
            insertInstruction(inst);
            return inst;
        } else {
            CallInst inst = new CallInst(name != null ? name : genTempName(), callee, args);
            insertInstruction(inst);
            return inst;
        }
    }
    
    public CallInst createCall(Function callee, List<Value> args) {
        return createCall(callee, args, null);
    }
    
    // Return 指令
    public ReturnInst createRet(Value value) {
        ReturnInst inst = new ReturnInst(value);
        insertInstruction(inst);
        return inst;
    }
    
    public ReturnInst createRetVoid() {
        ReturnInst inst = new ReturnInst();
        insertInstruction(inst);
        return inst;
    }
    
    // ZExt 指令
    public ZExtInst createZExt(Value value, codegen.ir.types.Type destType, String name) {
        ZExtInst inst = new ZExtInst(name != null ? name : genTempName(), value, destType);
        insertInstruction(inst);
        return inst;
    }
    
    public ZExtInst createZExt(Value value, codegen.ir.types.Type destType) {
        return createZExt(value, destType, null);
    }
    
    // Branch 指令
    public BranchInst createBr(BasicBlock target) {
        BranchInst inst = new BranchInst(target);
        insertInstruction(inst);
        // 建立 CFG 连接
        if (currentBlock != null) {
            currentBlock.addSuccessor(target);
        }
        return inst;
    }
    
    public BranchInst createCondBr(Value condition, BasicBlock trueTarget, BasicBlock falseTarget) {
        BranchInst inst = new BranchInst(condition, trueTarget, falseTarget);
        insertInstruction(inst);
        // 建立 CFG 连接
        if (currentBlock != null) {
            currentBlock.addSuccessor(trueTarget);
            currentBlock.addSuccessor(falseTarget);
        }
        return inst;
    }
}



