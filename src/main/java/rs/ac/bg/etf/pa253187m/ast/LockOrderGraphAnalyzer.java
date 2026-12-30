package rs.ac.bg.etf.pa253187m.ast;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.antlr.v4.runtime.ParserRuleContext;

import rs.ac.bg.etf.pa253187m.KDPParser.FunctionCallContext;
import rs.ac.bg.etf.pa253187m.KDPParser.ProcessDefinitionContext;
import rs.ac.bg.etf.pa253187m.KDPParser.VariableDeclarationContext;
import rs.ac.bg.etf.pa253187m.KDPParserBaseListener;
import rs.ac.bg.etf.pa253187m.symbols.Symbol;
import rs.ac.bg.etf.pa253187m.symbols.Symbol.SymbolType;

/** Builds the lock-order graph from a tree already validated by AstBuilder. */
public final class LockOrderGraphAnalyzer extends KDPParserBaseListener {
    private final LockOrderGraph lockOrderGraph = new LockOrderGraph();
    private final Set<Symbol> heldMutexes = new LinkedHashSet<>();
    private final List<String> warnings = new ArrayList<>();
    private Symbol currentProcess;

    public LockOrderGraph getLockOrderGraph() {
        return lockOrderGraph;
    }

    public List<String> getWarnings() {
        return List.copyOf(warnings);
    }

    @Override
    public void enterProcessDefinition(ProcessDefinitionContext ctx) {
        currentProcess = ctx.ctxSymbol;
    }

    @Override
    public void exitProcessDefinition(ProcessDefinitionContext ctx) {
        for (Symbol mutex : heldMutexes) {
            warn("Process exits while holding mutex " + mutex.getName(), ctx);
        }
        heldMutexes.clear();
        currentProcess = null;
    }

    @Override
    public void exitVariableDeclaration(VariableDeclarationContext ctx) {
        Symbol resource = ctx.ctxSymbol;
        if (resource.getType() == SymbolType.MUTEX) {
            lockOrderGraph.addMutex(resource);
        }
    }

    @Override
    public void exitFunctionCall(FunctionCallContext ctx) {
        String functionName = ctx.designator().ctxSymbol.getName();
        if (!functionName.equals("lock") && !functionName.equals("unlock")) {
            return;
        }

        Symbol mutex = ctx.argumentList().argument(0).ctxSymbol;
        if (functionName.equals("lock")) {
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

    private void warn(String message, ParserRuleContext ctx) {
        warnings.add(message + " [process=" + currentProcess.getName()
                + ", line=" + ctx.start.getLine() + "]");
    }
}
