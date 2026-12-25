package rs.ac.bg.etf.pa253187m.ast;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.antlr.v4.runtime.*;
import rs.ac.bg.etf.pa253187m.symbols.*;
import rs.ac.bg.etf.pa253187m.symbols.Symbol.SymbolKind;
import rs.ac.bg.etf.pa253187m.symbols.Symbol.SymbolType;
import rs.ac.bg.etf.pa253187m.KDPParser;
import rs.ac.bg.etf.pa253187m.KDPParserBaseListener;
import rs.ac.bg.etf.pa253187m.KDPParser.ConstantDeclarationContext;
import rs.ac.bg.etf.pa253187m.KDPParser.TypeIdContext;

public class AstBuilder extends KDPParserBaseListener {
    private final SymbolTable symbolTable = new SymbolTable();
    private final LockOrderGraph lockOrderGraph = new LockOrderGraph();
    private final Set<Symbol> heldMutexes = new LinkedHashSet<>();
    private final List<String> warnings = new ArrayList<>();
    private Symbol currentProcess;
    private Symbol lockFunction;
    private Symbol unlockFunction;

    public LockOrderGraph getLockOrderGraph() {
        return lockOrderGraph;
    }

    public List<String> getWarnings() {
        return List.copyOf(warnings);
    }

    @Override
    public void enterCompilationUnit(KDPParser.CompilationUnitContext ctx) {
        defineBuiltins();
        symbolTable.openScope("Global scope"); // Source declarations live below the universe scope.
        System.out.println("Enter: " + ctx.getText());
    }

    @Override
    public void exitCompilationUnit(KDPParser.CompilationUnitContext ctx) {
        System.out.println("Exit: " + ctx.getText());
        symbolTable.closeScope();
        System.out.println("Symbol table:");
        System.out.print(symbolTable.dump());
        System.out.println("Lock-order graph:");
        System.out.print(lockOrderGraph.dump());
        for (String warning : warnings) {
            System.out.println("Warning: " + warning);
        }
        List<Symbol> cycle = lockOrderGraph.findCycle();
        if (!cycle.isEmpty()) {
            System.out.println("Warning: potential deadlock (lock-order cycle): "
                    + cycle.stream().map(Symbol::getName).collect(Collectors.joining(" -> ")));
        }
    }

    @Override
    public void enterProcessDefinition(KDPParser.ProcessDefinitionContext ctx) {
        System.out.println("Enter process: " + ctx.ID().getText());
        currentProcess = new Symbol(SymbolType.VOID, SymbolKind.PROCESS, ctx.ID().getText());
        symbolTable.define(currentProcess.getName(), currentProcess);
        heldMutexes.clear();
        symbolTable.openScope("Process " + ctx.ID().getText() + " scope");
    }

    @Override
    public void exitProcessDefinition(KDPParser.ProcessDefinitionContext ctx) {
        System.out.println("Exit process: " + ctx.ID().getText());
        for (Symbol mutex : heldMutexes) {
            warn("Process exits while holding mutex " + mutex.getName(), ctx);
        }
        heldMutexes.clear();
        currentProcess = null;
        symbolTable.closeScope();
    }

    @Override
    public void enterVariableDeclaration(KDPParser.VariableDeclarationContext ctx) {

    }

    @Override
    public void exitVariableDeclaration(KDPParser.VariableDeclarationContext ctx) {
        TypeIdContext typeId = ctx.typeId();
        String typeName = typeId.ID().getText();
        Symbol type = symbolTable.lookup(typeName);
        if (type == null) {
            throw new SemanticException(typeName + " is not defined", ctx);
        }
        if (type.getKind() != SymbolKind.TYPE) {
            throw new SemanticException("Symbol " + type.getName() + " is not a type", ctx);
        }

        String varName = ctx.resourceId().getText();
        Symbol var = symbolTable.lookup(varName);
        if (var != null) {
            throw new SemanticException("Symbol is already defined", ctx);
        }

        Symbol resource = new Symbol(type.getType(), SymbolKind.VARIABLE, varName);
        symbolTable.define(varName, resource);
        if (resource.getType() == SymbolType.MUTEX) {
            lockOrderGraph.addMutex(resource);
        }
    }

    @Override
    public void enterArrayDeclaration(KDPParser.ArrayDeclarationContext ctx) {

    }

    @Override
    public void exitArrayDeclaration(KDPParser.ArrayDeclarationContext ctx) {
        TypeIdContext typeId = ctx.typeId();
        String typeName = typeId.ID().getText();
        Symbol type = symbolTable.lookup(typeName);
        if (type == null) {
            throw new SemanticException(typeName + " is not defined", ctx);
        }
        if (type.getKind() != SymbolKind.TYPE) {
            throw new SemanticException("Symbol " + type.getName() + " is not a type", ctx);
        }

        String varName = ctx.resourceId().getText();
        Symbol var = symbolTable.lookup(varName);
        if (var != null) {
            throw new SemanticException("Symbol is already defined", ctx);
        }

        Symbol resource = new Symbol(SymbolType.ARRAY, SymbolKind.VARIABLE, varName, type.getType(), 0);
        symbolTable.define(varName, resource);
    }

    @Override
    public void enterConstantDeclaration(KDPParser.ConstantDeclarationContext ctx) {

    }

    @Override
    public void exitConstantDeclaration(KDPParser.ConstantDeclarationContext ctx) {
        TypeIdContext typeId = ctx.typeId();
        String typeName = typeId.ID().getText();
        Symbol type = symbolTable.lookup(typeName);
        if (type == null) {
            throw new SemanticException(typeName + " is not defined", ctx);
        }
        if (type.getKind() != SymbolKind.TYPE) {
            throw new SemanticException("Symbol " + type.getName() + " is not a type", ctx);
        }

        String varName = ctx.resourceId().getText();
        Symbol var = symbolTable.lookup(varName);
        if (var != null) {
            throw new SemanticException("Symbol is already defined", ctx);
        }

        Symbol resource = new Symbol(type.getType(), SymbolKind.CONSTANT, varName);

        switch (type.getType()) {
            case SymbolType.INTEGER:
                // TODO: constexpr evaluation
                resource.setValue(new ConstValue.IntegerValue(1));
                break;
            default:
                throw new SemanticException(
                        "The Symbol " + varName + " of type " + type.getType() + " can not be constatnt",
                        ctx);
        }

        symbolTable.define(varName, resource);
    }

    @Override
    public void enterFunctionCall(KDPParser.FunctionCallContext ctx) {

    }

    @Override
    public void exitFunctionCall(KDPParser.FunctionCallContext ctx) {
        String functionName = ctx.designator().ID().getText();
        Symbol function = symbolTable.lookup(functionName);
        if (function == null || function.getKind() != SymbolKind.FUNCTION) {
            throw new SemanticException(functionName + " is not a defined function", ctx);
        }
        if (function != lockFunction && function != unlockFunction) {
            return;
        }
        if (currentProcess == null) {
            throw new SemanticException("Mutex operations must occur inside a process", ctx);
        }
        Symbol mutex = resolveMutexArgument(ctx);
        if (function == lockFunction) {
            if (heldMutexes.contains(mutex)) {
                warn("Locking already-held non-recursive mutex " + mutex.getName(), ctx);
            }
            for (Symbol held : heldMutexes) {
                lockOrderGraph.addEdge(held, mutex, currentProcess, ctx.start.getLine());
            }
            heldMutexes.add(mutex);
        } else if (!heldMutexes.remove(mutex)) {
            warn("Unlocking mutex " + mutex.getName() + " which is not held", ctx);
        }
    }

    private Symbol resolveMutexArgument(KDPParser.FunctionCallContext ctx) {
        if (ctx.argumentList() == null || ctx.argumentList().argument().size() != 1) {
            throw new SemanticException("Mutex operation requires exactly one argument", ctx);
        }
        KDPParser.ExpressionContext expression = ctx.argumentList().argument(0).expression();
        if (expression.MINUS() != null || expression.term().size() != 1
                || expression.term(0).factor().size() != 1
                || expression.term(0).factor(0).designator() == null) {
            throw new SemanticException("Mutex argument must be a mutex variable", ctx);
        }
        String name = expression.term(0).factor(0).designator().ID().getText();
        Symbol mutex = symbolTable.lookup(name);
        if (mutex == null) {
            throw new SemanticException("Mutex " + name + " is not defined", ctx);
        }
        if (mutex.getKind() != SymbolKind.VARIABLE || mutex.getType() != SymbolType.MUTEX) {
            throw new SemanticException(name + " is not a mutex variable", ctx);
        }
        return mutex;
    }

    private void warn(String message, ParserRuleContext ctx) {
        warnings.add(message + " [process=" + currentProcess.getName()
                + ", line=" + ctx.start.getLine() + "]");
    }

    private void defineBuiltins() {
        symbolTable.define("int", new Symbol(SymbolType.INTEGER, SymbolKind.TYPE, "int"));
        symbolTable.define("mutex", new Symbol(SymbolType.MUTEX, SymbolKind.TYPE, "mutex"));
        lockFunction = new Symbol(SymbolType.VOID, SymbolKind.FUNCTION, "lock");
        unlockFunction = new Symbol(SymbolType.VOID, SymbolKind.FUNCTION, "unlock");
        symbolTable.define("lock", lockFunction);
        symbolTable.define("unlock", unlockFunction);
    }
}

class SemanticException extends RuntimeException {
    public SemanticException(String message, ParserRuleContext errorContext) {
        super(message + " at line: " + errorContext.start.getLine());
    }
}
