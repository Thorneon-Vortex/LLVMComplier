package codegen.ir;

import codegen.ir.inst.Instruction;
import codegen.ir.values.*;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * IR 输出工具类 - 负责将 Module 输出为 LLVM IR 文本格式
 */
public class IRPrinter {
    
    private IRPrinter() {
        throw new AssertionError("This class cannot be instantiated.");
    }
    
    /**
     * 将 Module 转换为 LLVM IR 字符串
     * @param module IR 模块
     * @return LLVM IR 字符串
     */
    public static String moduleToString(Module module) {
        StringWriter stringWriter = new StringWriter();
        PrintWriter writer = new PrintWriter(stringWriter);
        
        printModule(module, writer);
        
        writer.close();
        return stringWriter.toString();
    }
    
    /**
     * 将 Module 输出到文件
     * @param module IR 模块
     * @param filename 输出文件名
     * @throws IOException 文件写入异常
     */
    public static void printModuleToFile(Module module, String filename) throws IOException {
        try (PrintWriter writer = new PrintWriter(new FileWriter(filename))) {
            printModule(module, writer);
        }
    }
    
    /**
     * 打印模块内容
     */
    private static void printModule(Module module, PrintWriter writer) {
        for (Function func : module.getFunctions()) {
            if (func.isDeclaration()) {
                printFunction(func, writer);
            }
        }
        writer.println();
        // 打印全局变量
        if (!module.getGlobalVariables().isEmpty()) {
            for (GlobalVariable globalVar : module.getGlobalVariables()) {
                printGlobalVariable(globalVar, writer);
            }
            writer.println();
        }
        
        // 打印函数声明和定义
        if (!module.getFunctions().isEmpty()) {
            // 先打印所有函数声明


            
            // 再打印所有函数定义
            for (Function func : module.getFunctions()) {
                if (!func.isDeclaration()) {
                    printFunction(func, writer);
                    writer.println();
                }
            }
        }
    }
    
    /**
     * 打印全局变量
     */
    private static void printGlobalVariable(GlobalVariable globalVar, PrintWriter writer) {
        StringBuilder sb = new StringBuilder();
        
        // 变量名
        sb.append(globalVar.getAsOperand()).append(" = ");
        
        // 链接类型（如果不是默认的外部链接）
        if (globalVar.getLinkage() != GlobalValue.LinkageType.EXTERNAL) {
            sb.append(globalVar.getLinkage().name().toLowerCase()).append(" ");
        }
        
        // global 或 constant 关键字
        if (globalVar.isConstant()) {
            sb.append("constant ");
        } else {
            sb.append("global ");
        }
        
        // 类型
        sb.append(globalVar.getValueType().toString());
        
        // 初始化值
        if (globalVar.hasInitializer()) {
            sb.append(" ").append(globalVar.getInitializer().getAsOperand());
        } else {
            sb.append(" undef");
        }
        
        writer.println(sb.toString());
    }
    
    /**
     * 打印函数
     */
    private static void printFunction(Function func, PrintWriter writer) {
        if (func.isDeclaration()) {
            // 函数声明
            printFunctionDeclaration(func, writer);
        } else {
            // 函数定义
            printFunctionDefinition(func, writer);
        }
    }
    
    /**
     * 打印函数声明
     */
    private static void printFunctionDeclaration(Function func, PrintWriter writer) {
        StringBuilder sb = new StringBuilder();
        sb.append("declare ");
        
        // 链接类型
        if (func.getLinkage() != GlobalValue.LinkageType.EXTERNAL) {
            sb.append(func.getLinkage().name().toLowerCase()).append(" ");
        }
        
        // 返回类型
        sb.append(func.getReturnType().toString()).append(" ");
        
        // 函数名
        sb.append(func.getAsOperand()).append("(");
        
        // 参数类型列表
        for (int i = 0; i < func.getParameterTypes().size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(func.getParameterTypes().get(i).toString());
        }
        
        sb.append(")");
        writer.println(sb.toString());
    }
    
    /**
     * 打印函数定义
     */
    private static void printFunctionDefinition(Function func, PrintWriter writer) {
        // 函数头
        StringBuilder header = new StringBuilder();
        header.append("define ");
        
        // 链接类型
        if (func.getLinkage() != GlobalValue.LinkageType.EXTERNAL) {
            header.append(func.getLinkage().name().toLowerCase()).append(" ");
        }
        
        // 返回类型
        header.append(func.getReturnType().toString()).append(" ");
        
        // 函数名
        header.append(func.getAsOperand()).append("(");
        
        // 参数列表
        for (int i = 0; i < func.getArguments().size(); i++) {
            if (i > 0) header.append(", ");
            Argument arg = func.getArguments().get(i);
            header.append(arg.getType().toString()).append(" ").append(arg.getAsOperand());
        }
        
        header.append(") {");
        writer.println(header.toString());
        
        // 函数体
        for (BasicBlock block : func.getBlocks()) {
            printBasicBlock(block, writer);
        }
        
        writer.println("}");
    }
    
    /**
     * 打印基本块
     */
    private static void printBasicBlock(BasicBlock block, PrintWriter writer) {
        // 基本块标签（第一个基本块通常不需要标签）
        Function parent = block.getParent();
        if (parent != null && parent.getBlocks().indexOf(block) > 0) {
            writer.println(block.getName() + ":");
        }
        
        // 打印指令
        for (Instruction inst : block.getInstructions()) {
            writer.println("  " + inst.toString());
        }
    }
    
    /**
     * 打印到控制台（用于调试）
     */
    public static void printModuleToConsole(Module module) {
        System.out.println("=== Generated LLVM IR ===");
        System.out.println(moduleToString(module));
        System.out.println("=== End of IR ===");
    }
}
