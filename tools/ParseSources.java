import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import com.sun.source.util.JavacTask;

/** Syntax-only Java parser. Does not require an Android SDK. */
public final class ParseSources {
    public static void main(String[] args) throws Exception {
        if (args.length==0) throw new IllegalArgumentException("Pass a source folder");
        List<File> files=new ArrayList<>();walk(new File(args[0]),files);
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics=new DiagnosticCollector<>();
        try (StandardJavaFileManager fm=compiler.getStandardFileManager(diagnostics,null,null)) {
            Iterable<? extends JavaFileObject> objects=fm.getJavaFileObjectsFromFiles(files);
            JavacTask task=(JavacTask)compiler.getTask(null,fm,diagnostics,
                java.util.Arrays.asList("-proc:none"),null,objects);
            task.parse();
            boolean errors=false;
            for(Diagnostic<? extends JavaFileObject> d:diagnostics.getDiagnostics()) {
                if(d.getKind()==Diagnostic.Kind.ERROR){errors=true;
                    System.err.println(d.getSource()+":"+d.getLineNumber()+" "+d.getMessage(null));
                }
            }
            if(errors)System.exit(1);
        }
        System.out.println("PASS: parsed "+files.size()+" Java files (syntax only)");
    }
    private static void walk(File file,List<File> result){
        if(file.isFile()&&file.getName().endsWith(".java"))result.add(file);
        else if(file.isDirectory()){File[] children=file.listFiles();if(children!=null)for(File f:children)walk(f,result);}
    }
}
