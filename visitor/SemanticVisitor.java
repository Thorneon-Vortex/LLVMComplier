package visitor;

import ast.Declaration;
import ast.Expression;
import ast.Statement;
import ast.declarationNodes.InitVal;
import ast.declarationNodes.VarDecl;
import ast.declarationNodes.VarDef;
import ast.expressionNodes.*;
import ast.statementNodes.*;
import ast.topLevelNodes.CompUnit;
import ast.topLevelNodes.FuncDef;
import ast.topLevelNodes.FuncParam;
import ast.topLevelNodes.mainFuncDef;
import codegen.ir.types.FunctionType;
import codegen.ir.types.Type;
import error.CompilerError;
import error.SemanticError;
import frontend.Token;
import frontend.TokenType;
import symbol.FuncSymbol;
import symbol.Symbol;
import symbol.SymbolTable;
import symbol.ValueSymbol;
import codegen.ir.Module;
import codegen.ir.IRBuilder;
import codegen.ir.inst.AllocaInst;
import codegen.ir.types.ArrayType;
import codegen.ir.values.*;
import codegen.ir.values.Function;
import codegen.ir.values.BasicBlock;
import visitor.util.generateIrUtil;
import visitor.util.caculateConstUtil;

import java.util.*;

public class SemanticVisitor {
    private SymbolTable symbolTable;
    private List<CompilerError> errors;

    // 状态维护
    private FuncSymbol currentFunction; // 用于检查 return 语句
    private int loopDepth; // 用于检查 break/continue

    //    // 新增：IR 生成相关
    private Module module;                    // 生成的 IR 模块
    private IRBuilder builder;               // IR 构建器
    private Function currentIRFunction;  // 当前正在生成的 IR 函数
    private BasicBlock currentBlock;         // 当前基本块
    private Stack<Map<String, Value>> localVariablesStack; // 局部变量映射栈
    private int varNameCounter = 0;          // 变量名计数器，用于生成唯一名称
    private int blockCounter = 0;            // 基本块计数器，用于生成唯一标签
    
    // 循环上下文栈，用于支持 break 和 continue
    private Stack<LoopContext> loopContextStack; // 循环上下文栈
    
    // 循环上下文类
    private static class LoopContext {
        BasicBlock condBlock;    // 条件检查块（continue跳转到这里）
        BasicBlock bodyBlock;    // 循环体块
        BasicBlock updateBlock;  // 更新块（for循环的update部分）
        BasicBlock exitBlock;    // 退出块（break跳转到这里）
        
        public LoopContext(BasicBlock condBlock, BasicBlock bodyBlock, BasicBlock updateBlock, BasicBlock exitBlock) {
            this.condBlock = condBlock;
            this.bodyBlock = bodyBlock;
            this.updateBlock = updateBlock;
            this.exitBlock = exitBlock;
        }
    }

    //private List<Expression> constExp;//

    public SemanticVisitor() {
        this.symbolTable = new SymbolTable();
        this.errors = new ArrayList<>();
        this.currentFunction = null;
        this.loopDepth = 0;

        // 新增初始化
        this.module = new Module("top_module");
        this.builder = new IRBuilder();
        this.currentIRFunction = null;
        this.currentBlock = null;
        this.localVariablesStack = new Stack<>();
        this.loopContextStack = new Stack<>();
        //this.constExp = new ArrayList<>();
    }

    // 新增：作用域栈管理方法
    private void enterVariableScope() {
        localVariablesStack.push(new HashMap<>());
    }
    
    private void exitVariableScope() {
        if (!localVariablesStack.isEmpty()) {
            localVariablesStack.pop();
        }
    }
    
    private void addLocalVariable(String name, Value value) {
        if (!localVariablesStack.isEmpty()) {
            localVariablesStack.peek().put(name, value);
        }
    }
    
    private Value lookupLocalVariable(String name) {
        // 从栈顶开始查找，实现变量遮蔽
        for (int i = localVariablesStack.size() - 1; i >= 0; i--) {
            Map<String, Value> scope = localVariablesStack.get(i);
            if (scope.containsKey(name)) {
                return scope.get(name);
            }
        }
        return null;
    }
    
    private void clearLocalVariables() {
        localVariablesStack.clear();
    }
    
    // 创建一个兼容的变量映射，用于传递给 generateIrUtil
    private Map<String, Value> getCurrentVariableMap() {
        Map<String, Value> currentMap = new HashMap<>();
        // 从底层到顶层遍历栈，后面的会覆盖前面的（实现变量遮蔽）
        for (Map<String, Value> scope : localVariablesStack) {
            currentMap.putAll(scope);
        }
        return currentMap;
    }
    
    /**
     * 生成表达式IR的辅助方法（支持短路求值）
     */
    private Value generateExpressionWithShortCircuit(Expression exp) {
        if (currentIRFunction == null) return null;
        
        generateIrUtil.BasicBlockRef blockRef = new generateIrUtil.BasicBlockRef(currentBlock);
        Value result = generateIrUtil.generateExpressionIR(exp, builder, getCurrentVariableMap(), 
                                                          module, symbolTable, currentIRFunction, blockRef);
        // 更新当前块（可能在短路求值中改变了）
        currentBlock = blockRef.block;
        return result;
    }



    // 主入口方法
    public Module analyze(CompUnit root) {
        visit(root);
        return this.module;
    }
    
    public List<CompilerError> getErrors() {
        return errors;
    }

    public List<Symbol> getAllSymbols() {
        List<Symbol> orderedSymbols = symbolTable.getAllSymbols();
        Collections.sort(orderedSymbols);
        return orderedSymbols;
    }

    // 我们将为每一种 AST 节点编写一个 visit 方法
    // public void visit(CompUnit node) { ... }
    // public void visit(FuncDef node) { ... }
   
    public void visit(CompUnit node) {
        symbolTable.enterScope(); // 进入全局作用域 (scopeId = 1)

        // 可以预定义一些库函数, 比如 getint()
        // symbolTable.addSymbol(new FuncSymbol("getint", "IntFunc", ...));
        symbolTable.addSymbol(new FuncSymbol("getint", "IntFunc", 1, null));
        symbolTable.addSymbol(new FuncSymbol("putint", "VoidFunc", 1, null));
        symbolTable.addSymbol(new FuncSymbol("putch", "VoidFunc", 1, null));
        symbolTable.addSymbol(new FuncSymbol("putstr", "VoidFunc", 1, null));

        //在ir中定义库函数
        createLibraryFunctions();
        if(node.getDeclarations() != null) {
            for (Declaration decl : node.getDeclarations()) {
                // VarDecl, FuncDef, mainFuncDef 都被视为 Declaration
                if (decl instanceof VarDecl) visit((VarDecl) decl);
                if (decl instanceof FuncDef) visit((FuncDef) decl);
                if (decl instanceof mainFuncDef) visit((mainFuncDef) decl);
            }
        }

        symbolTable.exitScope(); // 退出全局作用域
    }

    private void createLibraryFunctions() {
        // 创建 getint 函数声明 - 返回 i32，无参数
        FunctionType getintType = new FunctionType(builder.getInt32Type());
        Function getintFunc = new Function(getintType, "getint");
        getintFunc.setDeclaration(true);  // 设置为声明
        module.addFunction(getintFunc);
        
        // 创建 putint 函数声明 - 返回 void，参数 i32
        List<codegen.ir.types.Type> putintParams = Arrays.asList(builder.getInt32Type());
        FunctionType putintType = new FunctionType(builder.getVoidType(), putintParams);
        Function putintFunc = new Function(putintType, "putint");
        putintFunc.setDeclaration(true);  // 设置为声明
        // 添加参数
        Argument putintArg = new Argument(builder.getInt32Type(), "");
        putintFunc.addArgument(putintArg);
        module.addFunction(putintFunc);

        // 创建 putch 函数声明 - 返回 void，参数 i32
        List<Type> putchParams = Arrays.asList(builder.getInt32Type());
        FunctionType putchType = new FunctionType(builder.getVoidType(), putchParams);
        Function putchFunc = new Function(putchType, "putch");
        putchFunc.setDeclaration(true);  // 设置为声明
        // 添加参数
        Argument putchArg = new Argument(builder.getInt32Type(), "");
        putchFunc.addArgument(putchArg);
        module.addFunction(putchFunc);

        // 创建 putstr 函数声明 - 返回 void，参数 i8*（字符串指针）
        List<codegen.ir.types.Type> putstrParams = Arrays.asList(builder.getPointerType(builder.getInt8Type()));
        FunctionType putstrType = new FunctionType(builder.getVoidType(), putstrParams);
        Function putstrFunc = new Function(putstrType, "putstr");
        putstrFunc.setDeclaration(true);  // 设置为声明
        // 添加参数
        Argument putstrArg = new Argument(builder.getPointerType(builder.getInt8Type()), "");
        putstrFunc.addArgument(putstrArg);
        module.addFunction(putstrFunc);
    }

    public void visit(VarDecl node) {
        if(node.varDefs == null) return;
        for (VarDef def : node.varDefs) {
            // 先访问数组大小表达式
            if (def.indexExp != null) {
                visit(def.indexExp);
            }
            // 先访问初始化表达式
            if (def.initialValue != null) {
                visit(def.initialValue);
            }
            
            // 最后才添加符号到符号表
            Symbol newSymbol = createValueSymbolFromValDecl(def, node.isConst, node.isStatic);
            if (!symbolTable.addSymbol(newSymbol)) {
                errors.add(new SemanticError(def.ident.lineNum(), "b"));
            }
            
            // 新增：生成 IR
            if (currentIRFunction != null) {
                // 局部变量
                generateLocalVariableIR(def, node.isConst, node.isStatic);
            } else {
                // 全局变量
                generateGlobalVariableIR(def, node.isConst, node.isStatic);
            }
        }
    }
    
    /**
     * 生成局部变量的 IR
     */
    private void generateLocalVariableIR(VarDef def, boolean isConst, boolean isStatic) {
        String varName = def.ident.value();
        
        if (isStatic) {
            // static 局部变量应该作为全局变量处理
            generateStaticLocalVariableIR(def, isConst);
            return;
        }
        
        if (def.indexExp == null) {
            // 普通变量：int x; - 使用唯一名称
            String uniqueName = builder.getUniqueVariableName(varName);
            AllocaInst alloca = builder.createAlloca(builder.getInt32Type(), uniqueName);
            addLocalVariable(varName, alloca);
            
            // 如果有初始值
            if (def.initialValue != null) {
                Value initValue = generateIrUtil.generateExpressionIR(def.initialValue.getSingleValue(), 
                    builder, getCurrentVariableMap(), module, symbolTable);
                if (initValue != null) {
                    builder.createStore(initValue, alloca);
                }
            }
        } else {
            // 数组变量：int arr[10]; - 使用唯一名称
            Integer arraySize = caculateConstUtil.computeConstantValue(def.indexExp, symbolTable);
            if (arraySize != null) {
                ArrayType arrayType = builder.getArrayType(arraySize, builder.getInt32Type());
                String uniqueName = builder.getUniqueVariableName(varName);
                AllocaInst arrayAlloca = builder.createAlloca(arrayType, uniqueName);
                addLocalVariable(varName, arrayAlloca);
                
                // TODO: 处理数组初始化
                if (def.initialValue != null) {
                    generateArrayInitializationIR(arrayAlloca, def.initialValue, arraySize);
                }
            }
        }
    }
    
    /**
     * 生成static局部变量的 IR
     * 
     * 修复：使用唯一名称避免同一函数内不同作用域的static变量冲突
     * 例如：main中的static int a 和 main内部块中的static int a
     */
    private void generateStaticLocalVariableIR(VarDef def, boolean isConst) {
        String varName = def.ident.value();
        // 使用唯一名称生成器，确保每个static局部变量都有唯一的全局名称
        String globalName = builder.getUniqueVariableName(currentIRFunction.getName() + "." + varName);
        
        if (def.indexExp == null) {
            // static 普通变量
            Constant initializer = null;
            if (def.initialValue != null) {
                Integer constValue = caculateConstUtil.computeConstantValue(def.initialValue.getSingleValue(), symbolTable);
                if (constValue != null) {
                    initializer = builder.getInt32(constValue);
                }
            }
            
            if (initializer == null) {
                initializer = builder.getInt32(0); // static变量默认初始化为0
            }
            
            GlobalVariable staticVar = builder.createGlobalVariable(builder.getInt32Type(), globalName, initializer, isConst);
            staticVar.setLinkage(GlobalValue.LinkageType.INTERNAL); // static变量使用internal链接
            module.addGlobalVariable(staticVar);
            addLocalVariable(varName, staticVar); // 在局部变量映射中使用原名
        } else {
            // static 数组变量
            Integer arraySize = caculateConstUtil.computeConstantValue(def.indexExp, symbolTable);
            if (arraySize != null) {
                ArrayType arrayType = builder.getArrayType(arraySize, builder.getInt32Type());
                
                ConstantArray initializer = null;
                if (def.initialValue != null) {
                    initializer = generateGlobalArrayInitializer(def.initialValue, arrayType, arraySize);
                } else {
                    initializer = builder.getZeroArray(arrayType);
                }
                
                GlobalVariable staticArray = builder.createGlobalVariable(arrayType, globalName, initializer, isConst);
                staticArray.setLinkage(GlobalValue.LinkageType.INTERNAL);
                module.addGlobalVariable(staticArray);
                addLocalVariable(varName, staticArray);
            }
        }
    }
    
    /**
     * 生成全局变量的 IR
     */
    private void generateGlobalVariableIR(VarDef def, boolean isConst, boolean isStatic) {
        String varName = def.ident.value();
        
        if (def.indexExp == null) {
            // 普通全局变量
            Constant initializer = null;
            if (def.initialValue != null) {
                Integer constValue = caculateConstUtil.computeConstantValue(def.initialValue.getSingleValue(), symbolTable);
                if (constValue != null) {
                    initializer = builder.getInt32(constValue);
                }
            }
            
            if (initializer == null) {
                initializer = builder.getInt32(0); // 默认初始化为0
            }
            
            GlobalVariable globalVar = builder.createGlobalVariable(builder.getInt32Type(), varName, initializer, isConst);
            if (isStatic) {
                globalVar.setLinkage(GlobalValue.LinkageType.INTERNAL);
            }
            module.addGlobalVariable(globalVar);
        } else {
            // 全局数组变量
            Integer arraySize = caculateConstUtil.computeConstantValue(def.indexExp, symbolTable);
            if (arraySize != null) {
                ArrayType arrayType = builder.getArrayType(arraySize, builder.getInt32Type());
                
                ConstantArray initializer = null;
                if (def.initialValue != null) {
                    // 处理数组初始化
                    initializer = generateGlobalArrayInitializer(def.initialValue, arrayType, arraySize);
                } else {
                    initializer = builder.getZeroArray(arrayType);
                }
                
                GlobalVariable globalArray = builder.createGlobalVariable(arrayType, varName, initializer, isConst);
                if (isStatic) {
                    globalArray.setLinkage(GlobalValue.LinkageType.INTERNAL);
                }
                module.addGlobalVariable(globalArray);
            }
        }
    }
    
    /**
     * 生成全局数组初始化器
     */
    private ConstantArray generateGlobalArrayInitializer(InitVal initVal, ArrayType arrayType, int arraySize) {
        List<Constant> elements = new ArrayList<>();
        
        if (initVal.isExpression) {
            // 单个值初始化：const int arr[3] = {42}; -> [42, 0, 0]
            Integer constValue = caculateConstUtil.computeConstantValue(initVal.getSingleValue(), symbolTable);
            if (constValue != null) {
                elements.add(builder.getInt32(constValue));
            } else {
                elements.add(builder.getInt32(0));
            }
            
            // 填充剩余元素为0
            for (int i = 1; i < arraySize; i++) {
                elements.add(new ConstantInt(0, (codegen.ir.types.IntegerType) arrayType.getElementType()));
            }
        } else if (initVal.getListValue() != null) {
            // 列表初始化：const int arr[3] = {1, 2, 3};
            List<Expression> values = initVal.getListValue();
            for (int i = 0; i < arraySize; i++) {
                if (i < values.size()) {
                    Integer constValue = caculateConstUtil.computeConstantValue(values.get(i), symbolTable);
                    if (constValue != null) {
                        elements.add(new ConstantInt(constValue, (codegen.ir.types.IntegerType) arrayType.getElementType()));
                    } else {
                        elements.add(new ConstantInt(0, (codegen.ir.types.IntegerType) arrayType.getElementType()));
                    }
                } else {
                    // 填充剩余元素为0
                    elements.add(new ConstantInt(0, (codegen.ir.types.IntegerType) arrayType.getElementType()));
                }
            }
        } else {
            // 默认零初始化
            return builder.getZeroArray(arrayType);
        }
        
        return new ConstantArray(arrayType, elements);
    }
    
    /**
     * 生成数组初始化的 IR（简化版本）
     */
    private void generateArrayInitializationIR(Value arrayPtr, InitVal initVal, int arraySize) {
        // TODO: 完整实现数组初始化
        // 这里只是一个简化的实现
        if (initVal.isExpression) {
            // 单个值初始化：int arr[3] = {42}; -> arr[0] = 42, arr[1] = 0, arr[2] = 0
            Value initValue = generateIrUtil.generateExpressionIR(initVal.getSingleValue(), 
                builder, getCurrentVariableMap(), module, symbolTable);
            if (initValue != null) {
                Value elementPtr = builder.createGEP(arrayPtr, 
                    Arrays.asList(builder.getInt32(0), builder.getInt32(0)));
                builder.createStore(initValue, elementPtr);
            }
            
            // 对剩余元素执行零初始化
            for (int i = 1; i < arraySize; i++) {
                Value elementPtr = builder.createGEP(arrayPtr, 
                    Arrays.asList(builder.getInt32(0), builder.getInt32(i)));
                builder.createStore(builder.getInt32(0), elementPtr);
            }
        } else if (initVal.getListValue() != null) {
            // 列表初始化：int arr[3] = {1, 2, 3};
            List<Expression> values = initVal.getListValue();
            for (int i = 0; i < Math.min(values.size(), arraySize); i++) {
                Value elementValue = generateIrUtil.generateExpressionIR(values.get(i), 
                    builder, getCurrentVariableMap(), module, symbolTable);
                if (elementValue != null) {
                    Value elementPtr = builder.createGEP(arrayPtr, 
                        Arrays.asList(builder.getInt32(0), builder.getInt32(i)));
                    builder.createStore(elementValue, elementPtr);
                }
            }
            
            // 对剩余元素执行零初始化
            for (int i = values.size(); i < arraySize; i++) {
                Value elementPtr = builder.createGEP(arrayPtr, 
                    Arrays.asList(builder.getInt32(0), builder.getInt32(i)));
                builder.createStore(builder.getInt32(0), elementPtr);
            }
        }
    }

    public Symbol createValueSymbolFromValDecl(VarDef def, boolean isConst, boolean isStatic) {
        String name = def.ident.value();

        int scopeId = symbolTable.getCurrentScopeId();
        //return new Symbol(name, typeName, scopeId);
        if (isConst) {
            InitVal initialValue = def.initialValue;
            if (def.indexExp ==  null) {
                Integer constValue = caculateConstUtil.computeConstantValue(initialValue.getSingleValue(),symbolTable);

                return new ValueSymbol(name, "ConstInt", scopeId,constValue);
            } else {
                if (initialValue != null && initialValue.getListValue() != null) {
                    List<Integer> constValueList = new ArrayList<>();
                    for (Expression expression : initialValue.getListValue()) {
                        constValueList.add(caculateConstUtil.computeConstantValue(expression,symbolTable));
                    }
                    return new ValueSymbol(name, "ConstIntArray", scopeId, constValueList);
                }
                return new ValueSymbol(name, "ConstIntArray", scopeId);
            }
        } else {
            if (def.indexExp ==  null) {
                //return new ValueSymbol(name, "Int", scopeId);
                if (isStatic) {
                    return new ValueSymbol(name, "StaticInt", scopeId);
                } else {
                    return new ValueSymbol(name, "Int", scopeId);
                }
            } else {
                //return new ValueSymbol(name, "Array", scopeId);
                if (isStatic) {
                    return new ValueSymbol(name, "StaticIntArray", scopeId);
                }else {
                    return new ValueSymbol(name, "IntArray", scopeId);
                }
            }
        }

    }

    public void visit(FuncDef node) {
        //检查函数名是否重定义
        FuncSymbol funcSymbol = createSymbolFromFuncDef(node);
        if (!symbolTable.addSymbol(funcSymbol)) {
            errors.add(new SemanticError(node.ident.lineNum(), "b"));
        }
        this.currentFunction = funcSymbol;//设置函数上下文
        
        // 新增：创建 IR 函数
        Function irFunction = createIRFunction(node);
        module.addFunction(irFunction);
        this.currentIRFunction = irFunction;
        
        // 创建入口基本块
        BasicBlock entryBlock = new BasicBlock("entry");
        irFunction.addBasicBlock(entryBlock);
        builder.setInsertPoint(entryBlock);
        this.currentBlock = entryBlock;
        
        // 清空局部变量映射并重置变量计数器
        clearLocalVariables();
        enterVariableScope(); // 为函数创建第一个作用域
        builder.resetVariableCounters();
        
        symbolTable.enterScope();
        // 添加形参到新作用域
        if (node.getParams() != null) {
            for (int i = 0; i < node.getParams().size(); i++) {
                FuncParam param = node.getParams().get(i);
                Symbol paramSymbol = createValueSymbolFromFuncDef(param);
                // 错误检查b: 形参名重定义
                if (!symbolTable.addSymbol(paramSymbol)) {
                    errors.add(new SemanticError(param.ident.lineNum(), "b"));
                }
                
                // 新增：IR 参数处理
                Argument irArg = irFunction.getArguments().get(i);
                
                // 为参数分配内存并存储（使用 .addr 后缀避免名称冲突）
                codegen.ir.types.Type paramType = param.isArray ? 
                    builder.getPointerType(builder.getInt32Type()) : 
                    builder.getInt32Type();
                AllocaInst paramAlloca = builder.createAlloca(paramType, param.ident.value() + ".addr");
                builder.createStore(irArg, paramAlloca);
                addLocalVariable(param.ident.value(), paramAlloca);
            }
        }

        visit(node.body,true); // 遍历函数体

        // 错误检查g: 有返回值的函数缺少 return
        // 简化版：检查函数体最后一个语句是不是 return
        Block body = node.body;
        List<Statement> items = body.items == null ? new ArrayList<>() : body.items;
        boolean hasReturn = !items.isEmpty() && (items.get(items.size() - 1) instanceof ReturnStmt);

        if (!hasReturn && node.funcType.type() != TokenType.VOIDTK) {
            errors.add(new SemanticError(body.rightBrace.lineNum(), "g"));
        }
        
        // 如果函数没有显式返回，添加默认返回
        if (!currentBlock.hasTerminator()) {
            if (node.funcType.type() == TokenType.VOIDTK) {
                builder.createRetVoid();
            } else {
                builder.createRet(builder.getInt32(0)); // 默认返回0
            }
        }

        symbolTable.exitScope(); // 退出函数作用域
        this.currentFunction = null; // 清除上下文
        this.currentIRFunction = null;
        this.currentBlock = null;
        clearLocalVariables();
    }


    private Symbol createValueSymbolFromFuncDef(FuncParam param) {
        String name = param.ident.value();
        int scopeId = symbolTable.getCurrentScopeId();
        if (param.isArray) {
            return new ValueSymbol(name, "IntArray", scopeId);
        } else {
            return new ValueSymbol(name, "Int", scopeId);
        }
    }

    private FuncSymbol createSymbolFromFuncDef(FuncDef node) {
        boolean isVoid = node.funcType.type() == TokenType.VOIDTK;
        List<ValueSymbol> valueSymbols = node.paramsToSymbols(symbolTable.getCurrentScopeId()+1);
        return new FuncSymbol(node.ident.value(), isVoid ?  "VoidFunc" : "IntFunc"
                , symbolTable.getCurrentScopeId(),valueSymbols);
    }

    private FuncSymbol createSymbolFromFuncDef(mainFuncDef node) {
        return new FuncSymbol("main", "IntFunc", symbolTable.getCurrentScopeId(),null);
    }
    
    /**
     * 创建 IR 函数
     */
    private Function createIRFunction(FuncDef node) {
        // 确定返回类型
        codegen.ir.types.Type returnType = (node.funcType.type() == TokenType.VOIDTK) ? 
            builder.getVoidType() : builder.getInt32Type();
        
        // 确定参数类型
        List<codegen.ir.types.Type> paramTypes = new ArrayList<>();
        if (node.getParams() != null) {
            for (FuncParam param : node.getParams()) {
                codegen.ir.types.Type paramType = param.isArray ? 
                    builder.getPointerType(builder.getInt32Type()) : 
                    builder.getInt32Type();
                paramTypes.add(paramType);
            }
        }
        
        // 创建函数类型和函数
        FunctionType funcType = new FunctionType(returnType, paramTypes);
        Function irFunction = new Function(funcType, node.ident.value());
        
        // 添加参数
        if (node.getParams() != null) {
            for (FuncParam param : node.getParams()) {
                codegen.ir.types.Type paramType = param.isArray ? 
                    builder.getPointerType(builder.getInt32Type()) : 
                    builder.getInt32Type();
                Argument arg = new Argument(paramType, param.ident.value());
                irFunction.addArgument(arg);
            }
        }
        
        return irFunction;
    }

    public void visit(mainFuncDef node) {
        FuncSymbol symbolFromFuncDef = createSymbolFromFuncDef(node);
        this.currentFunction = symbolFromFuncDef;
        
        // 新增：创建 main 函数的 IR
        FunctionType mainFuncType = new FunctionType(builder.getInt32Type());
        Function mainIRFunction = new Function(mainFuncType, "main");
        module.addFunction(mainIRFunction);
        this.currentIRFunction = mainIRFunction;
        
        // 创建入口基本块
        BasicBlock entryBlock = new BasicBlock("entry");
        mainIRFunction.addBasicBlock(entryBlock);
        builder.setInsertPoint(entryBlock);
        this.currentBlock = entryBlock;
        
        // 清空局部变量映射并重置变量计数器
        clearLocalVariables();
        enterVariableScope(); // 为main函数创建第一个作用域
        builder.resetVariableCounters();
      
        symbolTable.enterScope();
        visit(node.body,true);

        Block body = node.body;
        List<Statement> items = body.items == null ? new ArrayList<>() : body.items;
        boolean hasReturn = !items.isEmpty() && (items.get(items.size() - 1) instanceof ReturnStmt);

        if (!hasReturn) {
            errors.add(new SemanticError(body.rightBrace.lineNum(), "g"));
        }
        
        // 如果 main 函数没有显式返回，添加默认返回
        if (!currentBlock.hasTerminator()) {
            builder.createRet(builder.getInt32(0)); // main 函数默认返回0
        }

        symbolTable.exitScope();
        this.currentFunction = null;
        this.currentIRFunction = null;
        this.currentBlock = null;
        clearLocalVariables();
    }

    public void visit(InitVal node) {
        if(node.isExpression) {
            visit(node.getSingleValue());
        }else{
            if (node.getListValue() != null) {
                for (Expression exp : node.getListValue()) {
                    visit(exp);
                }
            }
        }
    }

    public void visit(Block node,boolean isFunc) {
        //如果是函数的block，不用进入作用域
        if (!isFunc) {
            symbolTable.enterScope();
            // 进入新作用域时，推入新的变量映射层
            enterVariableScope();
        }
        if (node.items != null) {
            for (Statement item : node.items) {
                visit(item);
            }
        }
        if (!isFunc) {
            symbolTable.exitScope();
            // 退出作用域时，弹出当前层的变量映射
            // 这样外层变量会重新可见
            exitVariableScope();
        }
    }

    public void visit(Statement node) {
        if (node ==  null) return;
        if (node instanceof AssignStmt) visit((AssignStmt) node);
        if (node instanceof IfStmt) visit((IfStmt) node);
        if (node instanceof ForStmt) visit((ForStmt) node);
        if (node instanceof Block) visit((Block) node, false);
        if (node instanceof ReturnStmt) visit((ReturnStmt) node);
        if (node instanceof BreakStmt) visit((BreakStmt) node);
        if (node instanceof ContinueStmt) visit((ContinueStmt) node);
        if (node instanceof PrintfStmt) visit((PrintfStmt) node);
        if (node instanceof ExpStmt) visit((ExpStmt) node);
        if (node instanceof VarDecl) visit((VarDecl) node);
    }

    public void visit(AssignStmt node) {
        Token ident = node.lval.ident;
        //逐级查表，看看变量有没有定义过
        Symbol symbol = symbolTable.lookupSymbol(ident.value());
        if(symbol == null) {
            //检查是否未定义
            //errors.add(new SemanticError(ident.lineNum(), "c"));
        }
        else if (symbol instanceof ValueSymbol) {
            //检查是否是const
            ValueSymbol valueSymbol = (ValueSymbol) symbol;
            if (valueSymbol.getTypeName().startsWith("Const")) {
                errors.add(new SemanticError(ident.lineNum(), "h"));
            }
        }

        visit(node.lval);
        if (node.value != null) {
            visit(node.value);//计算初值？
        }

        // 新增：生成 IR
        if (currentIRFunction != null) {
            generateAssignmentIR(node);
        }
    }
    
    /**
     * 生成赋值语句的 IR
     */
    private void generateAssignmentIR(AssignStmt node) {
        // 生成右值表达式的 IR（支持短路求值）
        Value rvalue = generateExpressionWithShortCircuit(node.value);
        
        // 生成左值地址的 IR
        Value lvalPtr = generateIrUtil.generateLValIR(node.lval, true, builder, getCurrentVariableMap(), module, symbolTable);
        
        if (rvalue != null && lvalPtr != null) {
            builder.createStore(rvalue, lvalPtr);
        }
    }


    public void visit(IfStmt node) {
        // 如果正在生成IR，直接使用IR生成逻辑
        if (currentIRFunction != null) {
            generateIfStmtIR(node);
            return;
        }
        
        // 否则进行语义分析
        visit(node.condition);
        visit(node.thenBranch);
        if (node.elseBranch != null) {
            visit(node.elseBranch);
        }
    }
    
    /**
     * 生成if语句的 IR
     * if (cond) then_stmt [else else_stmt]
     * 
     * 生成的基本块结构：
     *   current_block:
     *     %cond_val = ...
     *     %cond_bool = icmp ne i32 %cond_val, 0
     *     br i1 %cond_bool, label %then_block, label %else_or_merge_block
     *   then_block:
     *     ... then statements ...
     *     br label %merge_block
     *   else_block: (如果有else)
     *     ... else statements ...
     *     br label %merge_block
     *   merge_block:
     *     ... continue ...
     */
    private void generateIfStmtIR(IfStmt node) {
        // 1. 先进行语义分析（仅语义分析，不生成IR）
        Function savedFunction = currentIRFunction;
        currentIRFunction = null;
        visit(node.condition);
        currentIRFunction = savedFunction;
        
        // 2. 生成条件表达式的值（支持短路求值）
        Value condValue = generateExpressionWithShortCircuit(node.condition);
        if (condValue == null) return;
        
        // 将条件值转换为布尔类型 (i1)
        Value condBool = builder.createICmpNE(condValue, builder.getInt32(0));
        
        // 创建基本块（使用唯一标签）
        int blockId = blockCounter++;
        BasicBlock thenBlock = new BasicBlock("if.then." + blockId);
        BasicBlock mergeBlock = new BasicBlock("if.end." + blockId);
        BasicBlock elseBlock = node.elseBranch != null ? new BasicBlock("if.else." + blockId) : null;
        
        // 生成条件分支
        if (elseBlock != null) {
            builder.createCondBr(condBool, thenBlock, elseBlock);
        } else {
            builder.createCondBr(condBool, thenBlock, mergeBlock);
        }
        
        // 生成 then 块
        currentIRFunction.addBasicBlock(thenBlock);
        builder.setInsertPoint(thenBlock);
        currentBlock = thenBlock;
        visit(node.thenBranch);
        
        // 如果 then 块没有终结指令（如return、break等），添加跳转到merge块
        if (!currentBlock.hasTerminator()) {
            builder.createBr(mergeBlock);
        }
        
        // 生成 else 块（如果有）
        if (elseBlock != null) {
            currentIRFunction.addBasicBlock(elseBlock);
            builder.setInsertPoint(elseBlock);
            currentBlock = elseBlock;
            visit(node.elseBranch);
            
            // 如果 else 块没有终结指令，添加跳转到merge块
            if (!currentBlock.hasTerminator()) {
                builder.createBr(mergeBlock);
            }
        }
        
        // 生成 merge 块
        currentIRFunction.addBasicBlock(mergeBlock);
        builder.setInsertPoint(mergeBlock);
        currentBlock = mergeBlock;
    }

    public void visit(ForStmt node) {
        // 如果正在生成IR，直接使用IR生成逻辑，避免重复处理
        if (currentIRFunction != null) {
            generateForStmtIR(node);
            return;
        }
        
        // 否则进行语义分析
        if (node.init != null) {
            for (AssignStmt assignStmt : node.init) {
                visit(assignStmt);
            }
        }
        if (node.condition != null) {
            visit(node.condition);
        }
        if (node.update != null) {
            for (AssignStmt assignStmt : node.update) {
                visit(assignStmt);
            }
        }
        
        loopDepth++;
        visit(node.body);
        loopDepth--;
    }
    
    /**
     * 生成for循环的 IR
     * for (init; cond; update) body
     * 
     * 生成的基本块结构：
     *   current_block:
     *     ... init statements ...
     *     br label %for.cond
     *   for.cond:
     *     %cond_val = ... (或者没有条件时直接为true)
     *     %cond_bool = icmp ne i32 %cond_val, 0
     *     br i1 %cond_bool, label %for.body, label %for.end
     *   for.body:
     *     ... body statements ...
     *     br label %for.update (或for.cond如果没有update)
     *   for.update:
     *     ... update statements ...
     *     br label %for.cond
     *   for.end:
     *     ... continue ...
     */
    private void generateForStmtIR(ForStmt node) {
        // 1. 先进行语义分析（仅语义分析，不生成IR）
        // 暂时禁用IR生成
        Function savedFunction = currentIRFunction;
        currentIRFunction = null;
        
        if (node.init != null) {
            for (AssignStmt assignStmt : node.init) {
                visit(assignStmt);
            }
        }
        if (node.condition != null) {
            visit(node.condition);
        }
        if (node.update != null) {
            for (AssignStmt assignStmt : node.update) {
                visit(assignStmt);
            }
        }
        
        // 恢复IR生成
        currentIRFunction = savedFunction;
        
        // 2. 生成初始化语句的IR
        if (node.init != null) {
            for (AssignStmt assignStmt : node.init) {
                generateAssignmentIR(assignStmt);
            }
        }
        
        // 2. 创建基本块（使用唯一标签）
        int blockId = blockCounter++;
        BasicBlock condBlock = new BasicBlock("for.cond." + blockId);
        BasicBlock bodyBlock = new BasicBlock("for.body." + blockId);
        BasicBlock updateBlock = node.update != null ? new BasicBlock("for.update." + blockId) : null;
        BasicBlock endBlock = new BasicBlock("for.end." + blockId);
        
        // 跳转到条件检查块
        builder.createBr(condBlock);
        
        // 3. 生成条件检查块
        currentIRFunction.addBasicBlock(condBlock);
        builder.setInsertPoint(condBlock);
        currentBlock = condBlock;
        
        if (node.condition != null) {
            // 有条件：生成条件表达式并进行条件分支（支持短路求值）
            Value condValue = generateExpressionWithShortCircuit(node.condition);
            if (condValue != null) {
                Value condBool = builder.createICmpNE(condValue, builder.getInt32(0));
                builder.createCondBr(condBool, bodyBlock, endBlock);
            } else {
                // 条件生成失败，直接跳转到body（不应该发生）
                builder.createBr(bodyBlock);
            }
        } else {
            // 没有条件：相当于 for(;;)，直接跳转到body（无限循环）
            builder.createBr(bodyBlock);
        }
        
        // 4. 生成循环体块
        currentIRFunction.addBasicBlock(bodyBlock);
        builder.setInsertPoint(bodyBlock);
        currentBlock = bodyBlock;
        
        // 推入循环上下文（用于break和continue）
        loopContextStack.push(new LoopContext(condBlock, bodyBlock, updateBlock, endBlock));
        loopDepth++;
        
        visit(node.body);
        
        loopDepth--;
        loopContextStack.pop();
        
        // 如果循环体没有终结指令，添加跳转
        if (!currentBlock.hasTerminator()) {
            if (updateBlock != null) {
                builder.createBr(updateBlock);
            } else {
                builder.createBr(condBlock);
            }
        }
        
        // 5. 生成更新块（如果有）
        if (updateBlock != null) {
            currentIRFunction.addBasicBlock(updateBlock);
            builder.setInsertPoint(updateBlock);
            currentBlock = updateBlock;
            
            if (node.update != null) {
                for (AssignStmt assignStmt : node.update) {
                    generateAssignmentIR(assignStmt);
                }
            }
            
            // 跳转回条件检查
            builder.createBr(condBlock);
        }
        
        // 6. 生成结束块
        currentIRFunction.addBasicBlock(endBlock);
        builder.setInsertPoint(endBlock);
        currentBlock = endBlock;
    }

    public void visit(ReturnStmt node) {
        // 在这里检查：如果当前在void函数中，且returnValue不为null，报f错误
        if (currentFunction != null &&
                currentFunction.getTypeName().equals("VoidFunc") &&
                node.returnValue != null) {
            errors.add(new SemanticError(node.getLineNum(), "f"));
        }
        if (node.returnValue != null) {
            visit(node.returnValue);
        }
        
        // 新增：生成 IR
        if (currentIRFunction != null) {
            generateReturnIR(node);
        }
    }
    
    /**
     * 生成返回语句的 IR
     */
    private void generateReturnIR(ReturnStmt node) {
        if (node.returnValue != null) {
            Value retValue = generateExpressionWithShortCircuit(node.returnValue);
            if (retValue != null) {
                builder.createRet(retValue);
            }
        } else {
            builder.createRetVoid();
        }
    }

    public void visit(BreakStmt node) {
        if (loopDepth == 0) {
            errors.add(new SemanticError(node.getLineNum(), "m"));
        }
        
        // 新增：生成 IR
        if (currentIRFunction != null && !loopContextStack.isEmpty()) {
            generateBreakStmtIR(node);
        }
    }
    
    /**
     * 生成break语句的 IR
     * break跳转到当前循环的退出块
     */
    private void generateBreakStmtIR(BreakStmt node) {
        if (loopContextStack.isEmpty()) return;
        
        LoopContext loopCtx = loopContextStack.peek();
        builder.createBr(loopCtx.exitBlock);
    }

    public void visit(ContinueStmt node) {
        if (loopDepth == 0) {
            errors.add(new SemanticError(node.getLineNum(), "m"));
        }
        
        // 新增：生成 IR
        if (currentIRFunction != null && !loopContextStack.isEmpty()) {
            generateContinueStmtIR(node);
        }
    }
    
    /**
     * 生成continue语句的 IR
     * continue跳转到当前循环的更新块（如果有），否则跳转到条件块
     */
    private void generateContinueStmtIR(ContinueStmt node) {
        if (loopContextStack.isEmpty()) return;
        
        LoopContext loopCtx = loopContextStack.peek();
        if (loopCtx.updateBlock != null) {
            builder.createBr(loopCtx.updateBlock);
        } else {
            builder.createBr(loopCtx.condBlock);
        }
    }

    public void visit(PrintfStmt node) {
        String value = node.formatString.value();
        //看看其中有多少%d
        int count = 0;
        for (int i = 0; i < value.length() - 1; i++) {
            if (value.charAt(i) == '%' && value.charAt(i + 1) == 'd') {
                count++;
            }
        }
        int argsCount = (node.args != null) ? node.args.size() : 0;
        if (count != argsCount)  {
            errors.add(new SemanticError(node.getLineNum(), "l"));
        }
        if (node.args != null) {
            for (Expression arg : node.args) {
                visit(arg);
            }
        }
        
        // 新增：生成 printf 的 IR
        if (currentIRFunction != null) {
            generatePrintfIR(node);
        }
    }
    
    /**
     * 生成 printf 语句的 IR
     */
    private void generatePrintfIR(PrintfStmt node) {
        String formatString = node.formatString.value();
        List<Expression> args = node.args != null ? node.args : new ArrayList<>();
        
        // 调用工具类生成 printf IR
        generateIrUtil.generatePrintfIR(formatString, args, builder, getCurrentVariableMap(), module, symbolTable);
    }

    public void visit(ExpStmt node) {
        if (node.expression != null) {
            visit(node.expression);
            
            // 新增：生成 IR（表达式语句的值会被丢弃，但支持短路求值）
            if (currentIRFunction != null) {
                generateExpressionWithShortCircuit(node.expression);
            }
        }
    }

    public void visit(Expression node) {
        if (node == null)return;
        if (node instanceof BinaryExp) {
            visit((BinaryExp) node);
        } else if (node instanceof UnaryExp) {
            visit((UnaryExp) node);
        } else if (node instanceof FuncCall) {
            visit((FuncCall) node);
        }
        else if (node instanceof LVal) {
            visit((LVal) node);
        } else if (node instanceof NumberLiteral) {
            visit((NumberLiteral) node);
        }
    }

    public void visit(BinaryExp node) {
        visit(node.left);
        visit(node.right);
    }

    public void visit(UnaryExp node) {
        visit(node.operand);
    }

    public void visit(LVal node) {
        Symbol symbol = symbolTable.lookupSymbol(node.ident.value());
        if (symbol == null ) {
            errors.add(new SemanticError(node.ident.lineNum(), "c"));
        }
        if (node.exp != null) {
            //System.out.println(node.exp);
            visit(node.exp);  // 检查数组索引表达式
        }
    }

    public void visit(NumberLiteral node) {
    }

    // ==========================================================
// == REPLACE your entire visit(FuncCall) method with this ==
// ==========================================================
    public void visit(FuncCall node) {
        if (node.args != null) {
            for (Expression arg : node.args) {
                visit(arg);
            }
        }
        // Step 1: Look up the symbol ONCE.
        Symbol symbol = symbolTable.lookupSymbol(node.ident.value());
        //boolean flag = false;
        // Step 2: Validate that it's a defined function.
        if (symbol == null || !(symbol instanceof FuncSymbol)) {
            errors.add(new SemanticError(node.getLineNum(), "c"));

            return; // CRITICAL: Stop further processing for this call.
        }

        // Now we know we have a valid function symbol.
        FuncSymbol funcSymbol = (FuncSymbol) symbol;

        // Step 3: Validate the number of arguments.
        int actualArgCount = (node.args != null) ? node.args.size() : 0;
        List<ValueSymbol> formalParams = funcSymbol.getParams();
        int expectedArgCount = (formalParams != null) ? formalParams.size() : 0;

        if (actualArgCount != expectedArgCount) {
            errors.add(new SemanticError(node.getLineNum(), "d"));

            return; // CRITICAL: Mismatched counts, so type checking is impossible. Stop.
        }

        // Step 4: If we reach here, counts are correct. Validate argument types.
        if (node.args != null) {
            for (int i = 0; i < actualArgCount; i++) {
                Expression actualArg = node.args.get(i);
                ValueSymbol formalParam = formalParams.get(i);

                // First, visit the argument expression itself to check for errors within it.
                //visit(actualArg);

                // Now, get types and compare.
                String formalType = formalParam.getTypeName();
                String actualType = getExpressionType(actualArg); // You need the helper method for this!
                if (actualType.equals("Unknown")) {
                    break;  // 无法确定类型，停止类型检查
                }
                boolean isFormalArray = formalType.contains("Array");
                boolean isActualArray = actualType.contains("Array");

                if (isFormalArray != isActualArray) {
                    errors.add(new SemanticError(node.getLineNum(), "e"));
                    break;
                }
            }
        }
    }

    private String getExpressionType(Expression exp) {
        if (exp == null) return "Unknown";
        if (exp instanceof NumberLiteral) {
            return "Int";
        }
        //新增
        //visit(exp);
        if (exp instanceof LVal) {
            LVal lval = (LVal) exp;
            Symbol symbol = symbolTable.lookupSymbol(lval.ident.value());
            if (symbol instanceof ValueSymbol) {
                ValueSymbol valueSymbol = (ValueSymbol) symbol;
                boolean isSymbolArray = valueSymbol.getTypeName().contains("Array");
                // If the symbol is an array BUT it's being accessed with an index (e.g., a[0]),
                // the type of the EXPRESSION is Int.
                if (isSymbolArray && lval.exp != null) {
                    return "Int";
                }
                // Otherwise, the expression type is the same as the symbol type.
                return valueSymbol.getTypeName();
            }
        }
        if (exp instanceof FuncCall) {
            FuncCall funcCall = (FuncCall) exp;
            Symbol symbol = symbolTable.lookupSymbol(funcCall.ident.value());
            if (symbol instanceof FuncSymbol) {
                String funcType = ((FuncSymbol) symbol).getTypeName();
                // The type of a function call expression is its return type.
                return funcType.equals("VoidFunc") ? "Void" : "Int";
            }
        }
        // For simplicity, assume all binary/unary operations result in an Int.
        if (exp instanceof BinaryExp || exp instanceof UnaryExp) {
            return "Int";
        }

        return "Unknown"; // Default case
    }

}