package boundaries;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import boundaries.KotlinAst.Source;
import org.jetbrains.kotlin.com.intellij.psi.PsiElement;
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.kotlin.psi.*;

/** Conservative syntax resolution; explicit imports are edges even when unused. */
final class References {
    private final Config config;
    private final SymbolIndex index;
    private final List<String> errors;
    private final Map<Source, Set<Source>> graph;

    References(Config c, SymbolIndex i, List<String> errors, Map<Source, Set<Source>> graph) {
        config = c; index = i; this.errors = errors; this.graph = graph;
    }

    void scan(Source source) {
        Map<String, String> imports = new LinkedHashMap<>();
        for (KtImportDirective imp : source.ast.getImportDirectives()) {
            if (imp.getImportedFqName() == null) continue;
            String name = imp.getImportedFqName().asString();
            if (imp.isAllUnder()) {
                if (index.projectWildcard(name)) error(source, "project-wildcard", name);
            } else {
                String alias = imp.getAliasName();
                String simple = alias == null ? name.substring(name.lastIndexOf('.') + 1) : alias;
                imports.put(simple, name);
                resolve(source, name, true);
            }
        }
        source.ast.accept(new KtTreeVisitorVoid() {
            @Override public void visitDotQualifiedExpression(KtDotQualifiedExpression e) {
                super.visitDotQualifiedExpression(e);
                if (ignored(e)) return;
                // A callable reference visits receiver + callable together, not its package-only receiver.
                if (e.getParent() instanceof KtCallableReferenceExpression callable
                        && callable.getReceiverExpression() == e) return;
                // Only the outermost pure dotted chain; do not report package prefixes as missing symbols.
                if (e.getParent() instanceof KtDotQualifiedExpression parent
                        && parent.getReceiverExpression() == e && KotlinAst.qualified(parent) != null) return;
                String name = KotlinAst.qualified(e);
                if (name != null) qualified(source, name, imports);
            }
            @Override public void visitCallableReferenceExpression(KtCallableReferenceExpression e) {
                super.visitCallableReferenceExpression(e);
                if (ignored(e)) return;
                String receiver = KotlinAst.qualified(e.getReceiverExpression());
                if (receiver != null)
                    qualified(source, receiver + "." + e.getCallableReference().getReferencedName(), imports);
            }
            @Override public void visitUserType(KtUserType t) {
                super.visitUserType(t);
                if (t.getParent() instanceof KtUserType || ignored(t)) return;
                String name = KotlinAst.typeName(t);
                if (name != null) qualified(source, name, imports);
            }
            @Override public void visitSimpleNameExpression(KtSimpleNameExpression e) {
                super.visitSimpleNameExpression(e);
                if (ignored(e)) return;
                String name = e.getReferencedName();
                String imported = imports.get(name);
                if (imported != null) resolve(source, imported, true);
                else {
                    // Kotlin permits same-package references with no import, including top-level functions.
                    String local = source.pkg.isEmpty() ? name : source.pkg + "." + name;
                    if (!index.lookup(local).isEmpty()) resolve(source, local, false);
                }
            }
        });
    }

    private boolean ignored(PsiElement e) {
        return PsiTreeUtil.getParentOfType(e, KtImportDirective.class, KtPackageDirective.class) != null;
    }

    private void qualified(Source s, String name, Map<String, String> imports) {
        if (name.indexOf('.') < 0) return;
        int dot = name.indexOf('.');
        String imported = imports.get(name.substring(0, dot));
        if (imported != null) resolve(s, imported + name.substring(dot), true);
        else if (index.owned(name)) resolve(s, name, true);
        else if (!index.lookup(s.pkg + "." + name).isEmpty()) resolve(s, s.pkg + "." + name, false);
        // Unqualified receiver members are not compiler-resolved: see documented limitations.
    }

    private void resolve(Source from, String name, boolean explicit) {
        Set<Source> targets = index.lookup(name);
        if (targets.isEmpty()) {
            if (explicit && index.owned(name) && !config.generated(name))
                error(from, "unmapped-project-reference", name);
            return;
        }
        for (Source to : targets) {
            if (to == from) continue;
            graph.get(from).add(to);
            if (from.test) {
                if (!to.entry && !(from.module != null && from.module.equals(to.module) && to.fixture))
                    error(from, "tests-through-entrypoints", name + " -> " + to.label(config));
            } else if (!(from.module != null && from.module.equals(to.module)) && to.module != null && !to.entry) {
                error(from, "entry-point-boundary", name + " -> " + to.label(config));
            }
        }
    }

    private void error(Source s, String code, String message) {
        String error = code + ": " + s.label(config) + " -> " + message;
        if (!errors.contains(error)) errors.add(error);
    }
}
