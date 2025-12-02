package visitor.util;

import ast.Expression;
import ast.expressionNodes.*;
import codegen.ir.IRBuilder;
import codegen.ir.Module;
import codegen.ir.values.*;
import symbol.SymbolTable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * IR 生成工具类 - 负责表达式的 IR 生成
 */
public class generateIrUtil {
    private generateIrUtil() {
        throw new AssertionError("This class cannot be instantiated.");
    }

    /**
     * 生成表达式的 IR
     * @param exp 表达式节点
     * @param builder IR 构建器
     * @param localVariables 局部变量映射
     * @param module IR 模块
     * @param symbolTable 符号表
     * @return 表达式的值
     */
    public static Value generateExpressionIR(Expression exp, IRBuilder builder, 
                                           Map<String, Value> localVariables, 
                                           Module module, SymbolTable symbolTable) {
        return generateExpressionIR(exp, builder, localVariables, module, symbolTable, null, null);
    }
    
    /**
     * 生成表达式的 IR（支持短路求值）
     * @param exp 表达式节点
     * @param builder IR 构建器
     * @param localVariables 局部变量映射
     * @param module IR 模块
     * @param symbolTable 符号表
     * @param currentFunction 当前函数（用于短路求值创建基本块）
     * @param currentBlockRef 当前基本块的引用（用于更新）
     * @return 表达式的值
     */
    public static Value generateExpressionIR(Expression exp, IRBuilder builder, 
                                           Map<String, Value> localVariables, 
                                           Module module, SymbolTable symbolTable,
                                           codegen.ir.values.Function currentFunction,
                                           BasicBlockRef currentBlockRef) {
        if (exp == null) return null;

        // 1. 数字字面量
        if (exp instanceof NumberLiteral) {
            NumberLiteral num = (NumberLiteral) exp;
            return builder.getInt32(Integer.parseInt(num.number.value()));
        }

        // 2. 左值表达式（变量访问）
        if (exp instanceof LVal) {
            return generateLValIR((LVal) exp, false, builder, localVariables, module, symbolTable);
        }

        // 3. 二元表达式（需要特殊处理短路求值）
        if (exp instanceof BinaryExp) {
            return generateBinaryExpIR((BinaryExp) exp, builder, localVariables, module, symbolTable, 
                                     currentFunction, currentBlockRef);
        }

        // 4. 一元表达式
        if (exp instanceof UnaryExp) {
            return generateUnaryExpIR((UnaryExp) exp, builder, localVariables, module, symbolTable,
                                    currentFunction, currentBlockRef);
        }

        // 5. 函数调用
        if (exp instanceof FuncCall) {
            return generateFuncCallIR((FuncCall) exp, builder, localVariables, module, symbolTable,
                                    currentFunction, currentBlockRef);
        }

        return null;
    }
    
    /**
     * 基本块引用类，用于在短路求值中更新当前基本块
     */
    public static class BasicBlockRef {
        public BasicBlock block;
        
        public BasicBlockRef(BasicBlock block) {
            this.block = block;
        }
    }

    /**
     * 生成左值表达式的 IR
     * @param lval 左值表达式
     * @param isStore 是否用于存储（true=获取地址，false=获取值）
     */
    public static Value generateLValIR(LVal lval, boolean isStore, IRBuilder builder, 
                                     Map<String, Value> localVariables, 
                                     Module module, SymbolTable symbolTable) {
        String varName = lval.ident.value();
        Value varPtr = localVariables.get(varName);
        
        if (varPtr == null) {
            // 可能是全局变量，从 module 中查找
            GlobalVariable globalVar = module.getGlobalVariable(varName);
            if (globalVar != null) {
                varPtr = globalVar;
            } else {
                // 错误：未定义的变量
                return null;
            }
        }
        
        if (lval.exp == null) {
            // 普通变量访问：int x; 使用 x
            if (isStore) {
                return varPtr; // 返回指针用于存储
            } else {
                return builder.createLoad(varPtr); // 加载值
            }
        } else {
            // 数组访问：int arr[10]; 使用 arr[i]
            Value index = generateExpressionIR(lval.exp, builder, localVariables, module, symbolTable);
            if (index == null) return null;
            
            Value elementPtr;
            
            // 检查是否是数组参数（函数参数传递的数组）
            if (varPtr.getType() instanceof codegen.ir.types.PointerType) {
                codegen.ir.types.PointerType ptrType = (codegen.ir.types.PointerType) varPtr.getType();
                if (ptrType.getElementType() instanceof codegen.ir.types.PointerType) {
                    // 这是数组参数：i32** -> 需要先 load 得到 i32*，然后 GEP
                    Value arrayPtr = builder.createLoad(varPtr);
                    elementPtr = builder.createGEP(arrayPtr, Arrays.asList(index));
                } else if (ptrType.getElementType() instanceof codegen.ir.types.ArrayType) {
                    // 这是局部数组：[N x i32]* -> 需要两个索引 (0, index)
                    elementPtr = builder.createGEP(varPtr, 
                        Arrays.asList(builder.getInt32(0), index));
                } else {
                    // 其他情况，按照原来的处理
                    elementPtr = builder.createGEP(varPtr, 
                        Arrays.asList(builder.getInt32(0), index));
                }
            } else {
                // 其他情况，按照原来的处理
                elementPtr = builder.createGEP(varPtr, 
                    Arrays.asList(builder.getInt32(0), index));
            }
            
            if (isStore) {
                return elementPtr; // 返回元素指针用于存储
            } else {
                return builder.createLoad(elementPtr); // 加载元素值
            }
        }
    }

    /**
     * 生成二元表达式的 IR
     */
    public static Value generateBinaryExpIR(BinaryExp binExp, IRBuilder builder, 
                                          Map<String, Value> localVariables, 
                                          Module module, SymbolTable symbolTable) {
        return generateBinaryExpIR(binExp, builder, localVariables, module, symbolTable, null, null);
    }
    
    /**
     * 生成二元表达式的 IR（支持短路求值）
     */
    public static Value generateBinaryExpIR(BinaryExp binExp, IRBuilder builder, 
                                          Map<String, Value> localVariables, 
                                          Module module, SymbolTable symbolTable,
                                          codegen.ir.values.Function currentFunction,
                                          BasicBlockRef currentBlockRef) {
        // 特殊处理短路求值运算符
        if (binExp.op.type() == frontend.TokenType.AND) {
            return generateLogicalAndIR(binExp, builder, localVariables, module, symbolTable, 
                                       currentFunction, currentBlockRef);
        }
        if (binExp.op.type() == frontend.TokenType.OR) {
            return generateLogicalOrIR(binExp, builder, localVariables, module, symbolTable,
                                      currentFunction, currentBlockRef);
        }
        
        // 对于非短路运算符，正常求值
        Value left = generateExpressionIR(binExp.left, builder, localVariables, module, symbolTable,
                                         currentFunction, currentBlockRef);
        Value right = generateExpressionIR(binExp.right, builder, localVariables, module, symbolTable,
                                          currentFunction, currentBlockRef);
        
        if (left == null || right == null) return null;
        
        switch (binExp.op.type()) {
            // 算术运算
            case PLUS:  return builder.createAdd(left, right);
            case MINU:  return builder.createSub(left, right);
            case MULT:  return builder.createMul(left, right);
            case DIV:   return builder.createSDiv(left, right);
            case MOD:   return builder.createSRem(left, right);
            
            // 关系运算（结果需要转换为 int 类型）
            case LSS:   return builder.createZExt(builder.createICmpSLT(left, right), builder.getInt32Type());
            case LEQ:   return builder.createZExt(builder.createICmpSLE(left, right), builder.getInt32Type());
            case GRE:   return builder.createZExt(builder.createICmpSGT(left, right), builder.getInt32Type());
            case GEQ:   return builder.createZExt(builder.createICmpSGE(left, right), builder.getInt32Type());
            case EQL:   return builder.createZExt(builder.createICmpEQ(left, right), builder.getInt32Type());
            case NEQ:   return builder.createZExt(builder.createICmpNE(left, right), builder.getInt32Type());
            
            default: return null;
        }
    }

    /**
     * 生成一元表达式的 IR
     */
    public static Value generateUnaryExpIR(UnaryExp unaryExp, IRBuilder builder, 
                                         Map<String, Value> localVariables, 
                                         Module module, SymbolTable symbolTable) {
        return generateUnaryExpIR(unaryExp, builder, localVariables, module, symbolTable, null, null);
    }
    
    /**
     * 生成一元表达式的 IR（支持短路求值）
     */
    public static Value generateUnaryExpIR(UnaryExp unaryExp, IRBuilder builder, 
                                         Map<String, Value> localVariables, 
                                         Module module, SymbolTable symbolTable,
                                         codegen.ir.values.Function currentFunction,
                                         BasicBlockRef currentBlockRef) {
        Value operand = generateExpressionIR(unaryExp.operand, builder, localVariables, module, symbolTable,
                                            currentFunction, currentBlockRef);
        if (operand == null) return null;
        
        switch (unaryExp.op.type()) {
            case PLUS:  
                return operand; // +x 就是 x
            case MINU:  
                return builder.createSub(builder.getInt32(0), operand); // -x 就是 0-x
            case NOT:   
                // !x 就是 x == 0，然后转换为 int 类型
                Value cmpResult = builder.createICmpEQ(operand, builder.getInt32(0));
                return builder.createZExt(cmpResult, builder.getInt32Type());
            default: 
                return null;
        }
    }

    /**
     * 生成函数调用的 IR
     */
    public static Value generateFuncCallIR(FuncCall funcCall, IRBuilder builder, 
                                         Map<String, Value> localVariables, 
                                         Module module, SymbolTable symbolTable,
                                         codegen.ir.values.Function currentFunction,
                                         BasicBlockRef currentBlockRef) {
        String funcName = funcCall.ident.value();
        Function callee = module.getFunction(funcName);
        
        if (callee == null) {
            // 错误：未定义的函数
            return null;
        }
        
        // 生成参数的 IR
        // 注意：C语言中参数求值顺序是未定义的，但很多编译器（如GCC）是从右到左求值
        // 为了匹配测试用例的预期行为，我们也采用从右到左的顺序
        List<Value> args = new ArrayList<>();
        if (funcCall.args != null) {
            // 先计算所有参数（从右到左）
            Value[] argValues = new Value[funcCall.args.size()];
            for (int i = funcCall.args.size() - 1; i >= 0; i--) {
                Expression arg = funcCall.args.get(i);
                argValues[i] = generateFunctionArgumentIR(arg, builder, localVariables, module, symbolTable, 
                                                         currentFunction, currentBlockRef);
            }
            // 然后按照从左到右的顺序添加到参数列表（调用时的顺序）
            for (int i = 0; i < argValues.length; i++) {
                if (argValues[i] != null) {
                    args.add(argValues[i]);
                }
            }
        }
        
        // 生成函数调用
        return builder.createCall(callee, args);
    }
    
    /**
     * 生成函数参数的 IR（特殊处理数组参数）
     */
    public static Value generateFunctionArgumentIR(Expression arg, IRBuilder builder, 
                                                 Map<String, Value> localVariables, 
                                                 Module module, SymbolTable symbolTable,
                                                 codegen.ir.values.Function currentFunction,
                                                 BasicBlockRef currentBlockRef) {
        // 如果参数是数组变量，需要获取数组的首地址而不是加载数组内容
        if (arg instanceof LVal) {
            LVal lval = (LVal) arg;
            String varName = lval.ident.value();
            Value varPtr = localVariables.get(varName);
            
            if (varPtr == null) {
                // 可能是全局变量
                GlobalVariable globalVar = module.getGlobalVariable(varName);
                if (globalVar != null) {
                    varPtr = globalVar;
                } else {
                    return null;
                }
            }
            
            // 检查是否是数组类型
            if (varPtr.getType() instanceof codegen.ir.types.PointerType) {
                codegen.ir.types.PointerType ptrType = (codegen.ir.types.PointerType) varPtr.getType();
                if (ptrType.getElementType() instanceof codegen.ir.types.ArrayType) {
                    // 这是局部数组，需要获取首地址：&arr[0]
                    if (lval.exp == null) {
                        // 数组名作为参数，转换为指向首元素的指针
                        return builder.createGEP(varPtr, 
                            Arrays.asList(builder.getInt32(0), builder.getInt32(0)));
                    } else {
                        // 数组元素作为参数，正常处理
                        return generateLValIR(lval, false, builder, localVariables, module, symbolTable);
                    }
                } else if (ptrType.getElementType() instanceof codegen.ir.types.PointerType) {
                    // 这是数组参数（函数参数），直接加载指针值
                    if (lval.exp == null) {
                        return builder.createLoad(varPtr);
                    } else {
                        // 数组参数的元素访问
                        return generateLValIR(lval, false, builder, localVariables, module, symbolTable);
                    }
                }
            } else if (varPtr instanceof GlobalVariable) {
                // 全局数组的处理
                GlobalVariable globalVar = (GlobalVariable) varPtr;
                if (globalVar.getValueType() instanceof codegen.ir.types.ArrayType) {
                    if (lval.exp == null) {
                        // 全局数组名作为参数，获取首地址
                        return builder.createGEP(varPtr, 
                            Arrays.asList(builder.getInt32(0), builder.getInt32(0)));
                    }
                }
            }
        }
        
        // 对于非数组参数，使用正常的表达式生成（支持短路求值）
        return generateExpressionIR(arg, builder, localVariables, module, symbolTable, 
                                   currentFunction, currentBlockRef);
    }

    /**
     * 生成逻辑与的 IR（短路求值）
     * left && right 等价于：
     * if (left) then right else false
     * 
     * 生成的IR结构：
     *   entry:
     *     %left_val = ...
     *     %left_bool = icmp ne i32 %left_val, 0
     *     br i1 %left_bool, label %and.rhs, label %and.end
     *   and.rhs:
     *     %right_val = ...
     *     %right_bool = icmp ne i32 %right_val, 0
     *     %right_int = zext i1 %right_bool to i32
     *     br label %and.end
     *   and.end:
     *     %result = phi i32 [ 0, %entry ], [ %right_int, %and.rhs ]
     */
    private static Value generateLogicalAndIR(BinaryExp binExp, IRBuilder builder, 
                                            Map<String, Value> localVariables, 
                                            Module module, SymbolTable symbolTable,
                                            codegen.ir.values.Function currentFunction,
                                            BasicBlockRef currentBlockRef) {
        // 如果没有函数上下文，无法创建基本块，返回null
        if (currentFunction == null || currentBlockRef == null) {
            return null;
        }
        
        // 记录当前基本块（entry块）
        BasicBlock entryBlock = currentBlockRef.block;
        
        // 1. 求值左操作数
        Value leftValue = generateExpressionIR(binExp.left, builder, localVariables, module, symbolTable,
                                              currentFunction, currentBlockRef);
        if (leftValue == null) return null;
        
        // 2. 将左操作数转换为布尔值
        Value leftBool = builder.createICmpNE(leftValue, builder.getInt32(0));
        
        // 3. 创建基本块（使用唯一标签）
        String uniqueSuffix = builder.getUniqueVariableName("");
        BasicBlock rhsBlock = new BasicBlock("and.rhs" + uniqueSuffix);
        BasicBlock endBlock = new BasicBlock("and.end" + uniqueSuffix);
        
        // 4. 创建条件分支：如果left为true，跳转到rhs块；否则跳转到end块（结果为0）
        builder.createCondBr(leftBool, rhsBlock, endBlock);
        
        // 5. 生成rhs块
        currentFunction.addBasicBlock(rhsBlock);
        builder.setInsertPoint(rhsBlock);
        currentBlockRef.block = rhsBlock;
        
        // 求值右操作数
        Value rightValue = generateExpressionIR(binExp.right, builder, localVariables, module, symbolTable,
                                               currentFunction, currentBlockRef);
        if (rightValue == null) rightValue = builder.getInt32(0);
        
        // 将右操作数转换为布尔值再转为int
        Value rightBool = builder.createICmpNE(rightValue, builder.getInt32(0));
        Value rightInt = builder.createZExt(rightBool, builder.getInt32Type());
        
        // 记录rhs块的出口（因为可能在求值right时改变了currentBlock）
        BasicBlock rhsExitBlock = currentBlockRef.block;
        
        // 跳转到end块
        builder.createBr(endBlock);
        
        // 6. 生成end块
        currentFunction.addBasicBlock(endBlock);
        builder.setInsertPoint(endBlock);
        currentBlockRef.block = endBlock;
        
        // 7. 使用alloca+store+load模式模拟phi节点
        // 注意：由于当前IR框架没有完整的phi支持，我们使用alloca+store+load模式
        // 使用唯一名称避免重复定义
        String uniqueName = builder.getUniqueVariableName("and.result");
        codegen.ir.inst.AllocaInst resultAlloca = new codegen.ir.inst.AllocaInst(uniqueName, builder.getInt32Type());
        entryBlock.insertBeforeTerminator(resultAlloca);
        
        // 在entry块设置结果为0
        codegen.ir.inst.StoreInst storeZero = new codegen.ir.inst.StoreInst(builder.getInt32(0), resultAlloca);
        entryBlock.insertBeforeTerminator(storeZero);
        
        // 在rhs块设置结果为rightInt
        codegen.ir.inst.StoreInst storeRight = new codegen.ir.inst.StoreInst(rightInt, resultAlloca);
        rhsExitBlock.insertBeforeTerminator(storeRight);
        
        // 在end块加载结果
        codegen.ir.inst.LoadInst loadResult = builder.createLoad(resultAlloca);
        
        return loadResult;
    }

    /**
     * 生成逻辑或的 IR（短路求值）
     * left || right 等价于：
     * if (left) then true else right
     * 
     * 生成的IR结构：
     *   entry:
     *     %left_val = ...
     *     %left_bool = icmp ne i32 %left_val, 0
     *     br i1 %left_bool, label %or.end, label %or.rhs
     *   or.rhs:
     *     %right_val = ...
     *     %right_bool = icmp ne i32 %right_val, 0
     *     %right_int = zext i1 %right_bool to i32
     *     br label %or.end
     *   or.end:
     *     %result = phi i32 [ 1, %entry ], [ %right_int, %or.rhs ]
     */
    private static Value generateLogicalOrIR(BinaryExp binExp, IRBuilder builder, 
                                           Map<String, Value> localVariables, 
                                           Module module, SymbolTable symbolTable,
                                           codegen.ir.values.Function currentFunction,
                                           BasicBlockRef currentBlockRef) {
        // 如果没有函数上下文，无法创建基本块，返回null
        if (currentFunction == null || currentBlockRef == null) {
            return null;
        }
        
        // 记录当前基本块（entry块）
        BasicBlock entryBlock = currentBlockRef.block;
        
        // 1. 求值左操作数
        Value leftValue = generateExpressionIR(binExp.left, builder, localVariables, module, symbolTable,
                                              currentFunction, currentBlockRef);
        if (leftValue == null) return null;
        
        // 2. 将左操作数转换为布尔值
        Value leftBool = builder.createICmpNE(leftValue, builder.getInt32(0));
        
        // 3. 创建基本块（使用唯一标签）
        String uniqueSuffix = builder.getUniqueVariableName("");
        BasicBlock rhsBlock = new BasicBlock("or.rhs" + uniqueSuffix);
        BasicBlock endBlock = new BasicBlock("or.end" + uniqueSuffix);
        
        // 4. 创建条件分支：如果left为true，跳转到end块（结果为1）；否则跳转到rhs块
        builder.createCondBr(leftBool, endBlock, rhsBlock);
        
        // 5. 生成rhs块
        currentFunction.addBasicBlock(rhsBlock);
        builder.setInsertPoint(rhsBlock);
        currentBlockRef.block = rhsBlock;
        
        // 求值右操作数
        Value rightValue = generateExpressionIR(binExp.right, builder, localVariables, module, symbolTable,
                                               currentFunction, currentBlockRef);
        if (rightValue == null) rightValue = builder.getInt32(0);
        
        // 将右操作数转换为布尔值再转为int
        Value rightBool = builder.createICmpNE(rightValue, builder.getInt32(0));
        Value rightInt = builder.createZExt(rightBool, builder.getInt32Type());
        
        // 记录rhs块的出口
        BasicBlock rhsExitBlock = currentBlockRef.block;
        
        // 跳转到end块
        builder.createBr(endBlock);
        
        // 6. 生成end块
        currentFunction.addBasicBlock(endBlock);
        builder.setInsertPoint(endBlock);
        currentBlockRef.block = endBlock;
        
        // 7. 使用alloca+store+load模式模拟phi节点
        // 使用唯一名称避免重复定义
        String uniqueName = builder.getUniqueVariableName("or.result");
        codegen.ir.inst.AllocaInst resultAlloca = new codegen.ir.inst.AllocaInst(uniqueName, builder.getInt32Type());
        entryBlock.insertBeforeTerminator(resultAlloca);
        
        // 在entry块设置结果为1
        codegen.ir.inst.StoreInst storeOne = new codegen.ir.inst.StoreInst(builder.getInt32(1), resultAlloca);
        entryBlock.insertBeforeTerminator(storeOne);
        
        // 在rhs块设置结果为rightInt
        codegen.ir.inst.StoreInst storeRight = new codegen.ir.inst.StoreInst(rightInt, resultAlloca);
        rhsExitBlock.insertBeforeTerminator(storeRight);
        
        // 在end块加载结果
        codegen.ir.inst.LoadInst loadResult = builder.createLoad(resultAlloca);
        
        return loadResult;
    }
    
    /**
     * 生成 printf 语句的 IR
     * @param formatString 格式字符串（包含引号）
     * @param args 参数列表
     */
    public static void generatePrintfIR(String formatString, List<Expression> args, 
                                      IRBuilder builder, Map<String, Value> localVariables, 
                                      Module module, SymbolTable symbolTable) {
        if (formatString == null || formatString.length() < 2) return;
        
        // 去掉字符串两端的引号
        String content = formatString.substring(1, formatString.length() - 1);
        
        // 解析格式字符串并生成相应的调用
        parsePrintfFormat(content, args, builder, localVariables, module, symbolTable);
    }
    
    /**
     * 解析 printf 格式字符串并生成 IR
     * 
     * 关键修复：先求值所有参数，然后再解析格式字符串
     * 这样可以确保参数中的函数调用按正确顺序执行
     */
    private static void parsePrintfFormat(String format, List<Expression> args, 
                                        IRBuilder builder, Map<String, Value> localVariables, 
                                        Module module, SymbolTable symbolTable) {
        // 步骤1：先求值所有参数（从左到右，因为printf的参数顺序很重要）
        List<Value> argValues = new ArrayList<>();
        for (Expression arg : args) {
            Value argValue = generateExpressionIR(arg, builder, localVariables, module, symbolTable);
            argValues.add(argValue);
        }
        
        // 步骤2：然后解析格式字符串并输出
        int argIndex = 0;
        StringBuilder currentString = new StringBuilder();
        
        for (int i = 0; i < format.length(); i++) {
            char c = format.charAt(i);
            
            if (c == '%' && i + 1 < format.length() && format.charAt(i + 1) == 'd') {
                // 遇到 %d，先输出之前积累的字符串
                if (currentString.length() > 0) {
                    outputString(currentString.toString(), builder, module);
                    currentString.setLength(0);
                }
                
                // 输出整数参数（使用预先求值的结果）
                if (argIndex < argValues.size()) {
                    Value argValue = argValues.get(argIndex);
                    if (argValue != null) {
                        outputInteger(argValue, builder, module);
                    }
                    argIndex++;
                }
                i++; // 跳过 'd'
                
            } else if (c == '\\' && i + 1 < format.length() && format.charAt(i + 1) == 'n') {
                // 遇到 \n，先输出之前积累的字符串
                if (currentString.length() > 0) {
                    outputString(currentString.toString(), builder, module);
                    currentString.setLength(0);
                }
                
                // 输出换行符
                outputCharacter(10, builder, module); // ASCII 10 = \n
                i++; // 跳过 'n'
                
            } else {
                // 普通字符，加入当前字符串
                currentString.append(c);
            }
        }
        
        // 输出剩余的字符串
        if (currentString.length() > 0) {
            outputString(currentString.toString(), builder, module);
        }
    }
    
    /**
     * 输出字符串 - 逐字符调用 putch
     */
    private static void outputString(String str, IRBuilder builder, Module module) {
        for (char c : str.toCharArray()) {
            outputCharacter((int) c, builder, module);
        }
    }
    
    /**
     * 输出单个字符 - 调用 putch
     */
    private static void outputCharacter(int ascii, IRBuilder builder, Module module) {
        Function putchFunc = module.getFunction("putch");
        if (putchFunc != null) {
            Value charValue = builder.getInt32(ascii);
            builder.createCall(putchFunc, Arrays.asList(charValue));
        }
    }
    
    /**
     * 输出整数 - 调用 putint
     */
    private static void outputInteger(Value intValue, IRBuilder builder, Module module) {
        Function putintFunc = module.getFunction("putint");
        if (putintFunc != null) {
            builder.createCall(putintFunc, Arrays.asList(intValue));
        }
    }
}
