import java.nio.file.*;
import java.util.*;
import javax.tools.*;
import com.sun.source.util.JavacTask;
import com.sun.source.tree.*;
import com.sun.source.util.TreeScanner;

/** Parses Java sources WITHOUT Android SDK and reports syntax diagnostics. */
public final class JavaSyntaxCheck {
  public static void main(String[] args) throws Exception {
    Path root=Paths.get(args.length>0?args[0]:"app/src/main/java");
    List<java.io.File> files=new ArrayList<>();
    try(var stream=Files.walk(root)){stream.filter(p->p.toString().endsWith(".java"))
      .forEach(p->files.add(p.toFile()));}
    JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
    DiagnosticCollector<JavaFileObject> diag=new DiagnosticCollector<>();
    StandardJavaFileManager fm=compiler.getStandardFileManager(diag,Locale.ROOT,java.nio.charset.StandardCharsets.UTF_8);
    Iterable<? extends JavaFileObject> units=fm.getJavaFileObjectsFromFiles(files);
    JavacTask task=(JavacTask)compiler.getTask(null,fm,diag,List.of("-proc:none"),null,units);
    int parsed=0;int[] duplicates={0};for(CompilationUnitTree u:task.parse()){
      parsed++;
      new TreeScanner<Void,Void>(){
        @Override public Void visitClass(ClassTree c,Void unused){
          Set<String> seen=new HashSet<>();
          for(Tree member:c.getMembers())if(member instanceof MethodTree m){
            StringBuilder signature=new StringBuilder(m.getName()).append('(');
            for(VariableTree parameter:m.getParameters())signature.append(parameter.getType().toString().replace("...","[]")).append(';');
            if(!seen.add(signature.toString())){duplicates[0]++;System.err.println(u.getSourceFile().getName()+": duplicate declared method "+c.getSimpleName()+"."+signature+")");}
          }
          return super.visitClass(c,unused);
        }
      }.scan(u,null);
    }
    int errors=0;for(Diagnostic<? extends JavaFileObject> d:diag.getDiagnostics()){
      if(d.getKind()==Diagnostic.Kind.ERROR){System.err.println(d);errors++;}
    }
    fm.close();
    if(errors>0||duplicates[0]>0||parsed!=files.size())throw new IllegalStateException("Java syntax validation failed: "+errors+" errors, "+duplicates[0]+" duplicate method signatures");
    System.out.println("PASS: parsed "+parsed+" Java source files");
  }
}
