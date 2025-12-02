import ast.topLevelNodes.CompUnit;
import error.CompilerError;
import frontend.Lexer;
import frontend.Token;
import frontend.TokenType;
import parser.Parser;
import symbol.Symbol;
import visitor.SemanticVisitor;
import codegen.ir.Module;
import codegen.ir.IRPrinter;
import util.ErrorWriter;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// 为了方便存储Token信息，我们创建一个简单的记录类（Record）
// Java 16+
public class Compiler {
    public static void main(String[] args) {
        // --- 文件路径定义 ---
        String inputFile = "testfile.txt";
        String symbolFile = "symbol.txt";
        String errorFile = "error.txt";
        String irFile = "llvm_ir.txt";  // LLVM IR 输出文件

        // --- 核心数据结构 ---
        List<CompilerError> allErrors = new ArrayList<>();
        List<Token> tokens;

        CompUnit compUnit = null;
        try {
            // --- 读取源代码 ---
            String sourceCode = new String(Files.readAllBytes(Paths.get(inputFile)), StandardCharsets.UTF_8);

            // ===================================
            //         1. 词法分析阶段
            // ===================================
            Lexer lexer = Lexer.getInstance();
            lexer.init(sourceCode);
            tokens = new ArrayList<>();

            while (true) {
                lexer.next(); // 分析下一个Token
                TokenType type = lexer.getTokenType();

                // 将所有分析出的Token（包括ERROR类型）都存起来，供语法分析使用
                tokens.add(new Token(type, lexer.getToken(), lexer.getLineNum()));

                if (type == TokenType.EOF) {
                    break; // 到达文件末尾
                }
            }

            // 收集词法阶段发现的错误
            allErrors.addAll(lexer.getErrors());


            // ===================================
            //         2. 语法分析阶段
            // ===================================

            // 使用 StringWriter 来缓存正确的输出。
            // 这样，如果最后发现了任何错误，我们就可以不输出 parser.txt，只输出 error.txt。
            StringWriter stringWriter = new StringWriter();
            try (PrintWriter parserOutputWriter = new PrintWriter(stringWriter)) {

                Parser parser = new Parser(tokens, parserOutputWriter);
                compUnit = parser.parse();// 启动语法分析过程,并拿到语法树根节点

                // 收集语法阶段发现的错误
                allErrors.addAll(parser.getErrors());
            }
            // ===================================
            //         3. 语义分析阶段
            // ===================================
            SemanticVisitor semanticVisitor = new SemanticVisitor();
            Module irModule = semanticVisitor.analyze(compUnit);  // 同时进行语义分析和 IR 生成

            allErrors.addAll(semanticVisitor.getErrors());


            // ===================================
            //         4. 决策与输出阶段
            // ===================================
            //测试
            //allErrors.clear();

            if (!allErrors.isEmpty()) {
                // 如果有错误，输出错误信息并终止程序
                
                // **关键步骤：对所有收集到的错误按行号排序**
                Collections.sort(allErrors);

                // 使用 ErrorWriter 输出错误
                ErrorWriter.writeErrorsToFile(allErrors, errorFile);
                ErrorWriter.printErrorsToConsole(allErrors);

                System.out.println("Compilation failed. Errors written to " + errorFile);
                System.exit(1);  // 程序终止

            } else {
                // 如果没有任何错误，则输出符号表和生成 IR
                
                // ===================================
                //         5. 输出符号表
                // ===================================
                try (PrintWriter symbolWriter = new PrintWriter(symbolFile, StandardCharsets.UTF_8)) {
                    List<Symbol> allSymbols = semanticVisitor.getAllSymbols();
                    for(int i = 0; i < allSymbols.size(); i++) {
                        Symbol symbol = allSymbols.get(i);
                        if (symbol.getName().equals("main") || symbol.getName().equals("getint") ||
                            symbol.getName().equals("putint") || symbol.getName().equals("putch") || 
                            symbol.getName().equals("putstr")) {
                            continue;  // 跳过预定义函数
                        }
                        symbolWriter.println(symbol.toString());
                    }
                }
                
                // ===================================
                //         6. 生成和输出 LLVM IR
                // ===================================
                try {
                    // 输出 IR 到文件
                    IRPrinter.printModuleToFile(irModule, irFile);
                    
                } catch (IOException e) {
                    System.err.println("Error writing IR file: " + e.getMessage());
                    e.printStackTrace();
                }
            }

        } catch (IOException e) {
            System.err.println("Error processing file: " + e.getMessage());
            e.printStackTrace();
        }
    }
}