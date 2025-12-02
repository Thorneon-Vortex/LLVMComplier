package util;

import error.CompilerError;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

/**
 * 错误输出工具类 - 负责将编译错误输出到文件
 */
public class ErrorWriter {
    
    private ErrorWriter() {
        throw new AssertionError("This class cannot be instantiated.");
    }
    
    /**
     * 将错误列表输出到文件
     * @param errors 错误列表
     * @param filename 输出文件名
     * @throws IOException 文件写入异常
     */
    public static void writeErrorsToFile(List<CompilerError> errors, String filename) throws IOException {
        try (PrintWriter writer = new PrintWriter(new FileWriter(filename))) {
            for (CompilerError error : errors) {
                writer.println(error.toString());
            }
        }
    }
    
    /**
     * 将错误列表输出到控制台
     * @param errors 错误列表
     */
    public static void printErrorsToConsole(List<CompilerError> errors) {
        System.err.println("=== Compilation Errors ===");
        for (CompilerError error : errors) {
            System.err.println(error.toString());
        }
        System.err.println("=== End of Errors ===");
    }
    
    /**
     * 检查是否有错误
     * @param errors 错误列表
     * @return 是否有错误
     */
    public static boolean hasErrors(List<CompilerError> errors) {
        return errors != null && !errors.isEmpty();
    }
}
