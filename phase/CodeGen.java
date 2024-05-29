package pins24.phase;

import java.util.*;
import pins24.common.*;
import pins24.common.AST.AssignStmt;
import pins24.common.AST.AtomExpr;
import pins24.common.AST.BinExpr;
import pins24.common.AST.BinExpr.Oper;
import pins24.common.Mem.RelAccess;
import pins24.common.AST.CallExpr;
import pins24.common.AST.ExprStmt;
import pins24.common.AST.FunDef;
import pins24.common.AST.IfStmt;
import pins24.common.AST.Init;
import pins24.common.AST.LetStmt;
import pins24.common.AST.Nodes;
import pins24.common.AST.ParDef;
import pins24.common.AST.UnExpr;
import pins24.common.AST.VarDef;
import pins24.common.AST.VarExpr;
import pins24.common.AST.WhileStmt;
import pins24.common.PDM.DataInstr;
import pins24.common.PDM.PUSH;

/**
 * Generiranje kode.
 */
public class CodeGen {

	@SuppressWarnings({ "doclint:missing" })
	public CodeGen() {
		throw new Report.InternalError();
	}

	/**
	 * Abstraktno sintaksno drevo z dodanimi atributi izracuna pomnilniske
	 * predstavitve.
	 * 
	 * Atributi:
	 * <ol>
	 * <li>({@link Abstr}) lokacija kode, ki pripada posameznemu vozliscu;</li>
	 * <li>({@link SemAn}) definicija uporabljenega imena;</li>
	 * <li>({@link SemAn}) ali je dani izraz levi izraz;</li>
	 * <li>({@link Memory}) klicni zapis funkcije;</li>
	 * <li>({@link Memory}) dostop do parametra;</li>
	 * <li>({@link Memory}) dostop do spremenljivke;</li>
	 * <li>({@link CodeGen}) seznam ukazov, ki predstavljajo kodo programa;</li>
	 * <li>({@link CodeGen}) seznam ukazov, ki predstavljajo podatke programa.</li>
	 * </ol>
	 */
	public static class AttrAST extends Memory.AttrAST {

		/** Atribut: seznam ukazov, ki predstavljajo kodo programa. */
		public final Map<AST.Node, List<PDM.CodeInstr>> attrCode;

		/** Atribut: seznam ukazov, ki predstavljajo podatke programa. */
		public final Map<AST.Node, List<PDM.DataInstr>> attrData;

		/**
		 * Ustvari novo abstraktno sintaksno drevo z dodanimi atributi generiranja kode.
		 * 
		 * @param attrAST  Abstraktno sintaksno drevo z dodanimi atributi pomnilniske
		 *                 predstavitve.
		 * @param attrCode Attribut: seznam ukazov, ki predstavljajo kodo programa.
		 * @param attrData Attribut: seznam ukazov, ki predstavljajo podatke programa.
		 */
		public AttrAST(final Memory.AttrAST attrAST, final Map<AST.Node, List<PDM.CodeInstr>> attrCode,
				final Map<AST.Node, List<PDM.DataInstr>> attrData) {
			super(attrAST);
			this.attrCode = attrCode;
			this.attrData = attrData;
		}

		/**
		 * Ustvari novo abstraktno sintaksno drevo z dodanimi atributi generiranja kode.
		 * 
		 * @param attrAST Abstraktno sintaksno drevo z dodanimi atributi generiranja
		 *                kode.
		 */
		public AttrAST(final AttrAST attrAST) {
			super(attrAST);
			this.attrCode = attrAST.attrCode;
			this.attrData = attrAST.attrData;
		}

		@Override
		public String head(final AST.Node node, final boolean highlighted) {
			final StringBuffer head = new StringBuffer();
			head.append(super.head(node, false));
			return head.toString();
		}

		@Override
		public void desc(final int indent, final AST.Node node, final boolean highlighted) {
			super.desc(indent, node, false);
			System.out.print(highlighted ? "\033[31m" : "");
			if (attrCode.get(node) != null) {
				List<PDM.CodeInstr> instrs = attrCode.get(node);
				if (instrs != null) {
					if (indent > 0)
						System.out.printf("%" + indent + "c", ' ');
					System.out.printf("--- Code: ---\n");
					for (final PDM.CodeInstr instr : instrs) {
						if (indent > 0)
							System.out.printf("%" + indent + "c", ' ');
						System.out.println((instr instanceof PDM.LABEL ? "" : "  ") + instr.toString());
					}
				}
			}
			if (attrData.get(node) != null) {
				List<PDM.DataInstr> instrs = attrData.get(node);
				if (instrs != null) {
					if (indent > 0)
						System.out.printf("%" + indent + "c", ' ');
					System.out.printf("--- Data: ---\n");
					for (final PDM.DataInstr instr : instrs) {
						if (indent > 0)
							System.out.printf("%" + indent + "c", ' ');
						System.out.println((instr instanceof PDM.LABEL ? "" : "  ") + instr.toString());
					}
				}
			}
			System.out.print(highlighted ? "\033[30m" : "");
			return;
		}

	}

	/**
	 * Izracuna kodo programa
	 * 
	 * @param memoryAttrAST Abstraktno sintaksno drevo z dodanimi atributi izracuna
	 *                      pomnilniske predstavitve.
	 * @return Abstraktno sintaksno drevo z dodanimi atributi izracuna pomnilniske
	 *         predstavitve.
	 */
	public static AttrAST generate(final Memory.AttrAST memoryAttrAST) {
		AttrAST attrAST = new AttrAST(memoryAttrAST, new HashMap<AST.Node, List<PDM.CodeInstr>>(),
				new HashMap<AST.Node, List<PDM.DataInstr>>());
		(new CodeGenerator(attrAST)).generate();
		return attrAST;
	}

	/**
	 * Generiranje kode v abstraktnem sintaksnem drevesu.
	 */
	private static class CodeGenerator {

		/**
		 * Abstraktno sintaksno drevo z dodanimi atributi izracuna pomnilniske
		 * predstavitve.
		 */
		private final AttrAST attrAST;

		/** Stevec anonimnih label. */
		private int labelCounter = 0;
		private int ifCounter = 0;
		private int whileCounter = 0;
		/**
		 * Ustvari nov generator kode v abstraktnem sintaksnem drevesu.
		 * 
		 * @param attrAST Abstraktno sintaksno drevo z dodanimi atributi izracuna
		 *                pomnilniske predstavitve.
		 */
		public CodeGenerator(final AttrAST attrAST) {
			this.attrAST = attrAST;
		}

		/**
		 * Sprozi generiranje kode v abstraktnem sintaksnem drevesu.
		 * 
		 * @return Abstraktno sintaksno drevo z dodanimi atributi izracuna pomnilniske
		 *         predstavitve.
		 */
		public AttrAST generate() {
			attrAST.ast.accept(new Generator(), null);
			return new AttrAST(attrAST, Collections.unmodifiableMap(attrAST.attrCode),
					Collections.unmodifiableMap(attrAST.attrData));
		}

		/** Obiskovalec, ki generira kodo v abstraktnem sintaksnem drevesu. */
		private class Generator implements AST.FullVisitor<List<PDM.CodeInstr>, Mem.Frame> {

			@SuppressWarnings({ "doclint:missing" })
			public Generator() {
			}
			
			public final Map<String, FunDef> functions = new HashMap<String, FunDef>();
			public final Map<FunDef, String> functionNames = new HashMap<FunDef,String>();

			@Override
		public List<PDM.CodeInstr> visit(final Nodes<? extends AST.Node> nodes, final Mem.Frame arg) {
			List<PDM.CodeInstr> ret = new ArrayList<PDM.CodeInstr>();
			for (final AST.Node node : nodes)
				ret.addAll(node.accept(this, arg));
			return ret;
		}
		@Override
		public List<PDM.CodeInstr> visit(final FunDef funDef, final Mem.Frame arg) {
			List<PDM.CodeInstr> ret = new ArrayList<PDM.CodeInstr>();
			if(!funDef.stmts.getAll().isEmpty()){
				Mem.Frame frame = arg;
				String name = "";
				if(frame==null){
					frame = attrAST.attrFrame.get(funDef);
					name = funDef.name;
					functionNames.put(funDef,name);
				}
				else{
					name = frame.name + "." + funDef.name;
					String tmpName = name;
					int p = 0;
					while(functions.get(name)!=null){
						p++;
						name=tmpName +  ","+ String.valueOf(p);
					}
					functions.put(name, funDef);
					functionNames.put(funDef,name);
					frame = attrAST.attrFrame.get(funDef);
					Mem.Frame newframe = new Mem.Frame(name, frame.depth, frame.parsSize, frame.varsSize,frame.debugPars, frame.debugVars);
					frame=newframe;
				}
				ret.add(new PDM.LABEL(name,null));
				//ret.add(new PDM.PUSH(4-frame.parsSize,null));
				ret.add(new PDM.PUSH(8-frame.varsSize,null));
				ret.add(new PDM.POPN(null));
				ret.addAll(funDef.pars.accept(this, frame));
				ret.addAll(funDef.stmts.accept(this, frame));
				ret.add(new PDM.PUSH(frame.parsSize - 4,null));
				ret.add(new PDM.RETN(frame, null));
				attrAST.attrCode.put(funDef, ret);
			}
			return new ArrayList<PDM.CodeInstr>(); //ret;
		}

		@Override
		public List<PDM.CodeInstr> visit(final ParDef parDef, final Mem.Frame arg) {
			List<PDM.CodeInstr> ret = new ArrayList<PDM.CodeInstr>();
			/*
			Mem.Access access = attrAST.attrParAccess.get(parDef);
			ret.add(new PDM.REGN(PDM.REGN.Reg.FP,null));
			ret.add(new PDM.PUSH(((RelAccess)access).offset, null));
			ret.add(new PDM.OPER(PDM.OPER.Oper.ADD, null));
			ret.add(new PDM.LOAD(null));
			*/
			attrAST.attrCode.put(parDef, ret);
			return ret;
		}

		@Override
		public List<PDM.CodeInstr> visit(final VarDef varDef, final Mem.Frame arg) {
			List<PDM.CodeInstr> ret = new ArrayList<PDM.CodeInstr>();
			ret.addAll(varDef.inits.accept(this, arg));
			Mem.Access access = attrAST.attrVarAccess.get(varDef);
			ArrayList<PDM.DataInstr> data = new ArrayList<PDM.DataInstr>();
			if(arg ==null){

			}
			
			if(access instanceof Mem.AbsAccess){
				data.add(new PDM.LABEL(varDef.name, null));
				data.add(new PDM.SIZE(access.size,null));
				ret.add(new PDM.NAME(varDef.name, null));
				ret.add(new PDM.NAME(String.format(":%d" ,labelCounter), null));
				ret.add(new PDM.INIT(null));
			}
			else{
				ret.add(new PDM.REGN(PDM.REGN.Reg.FP,null));
				ret.add(new PDM.PUSH(((RelAccess)access).offset, null));
				ret.add(new PDM.OPER(PDM.OPER.Oper.ADD, null));
				ret.add(new PDM.NAME(String.format(":%d" ,labelCounter), null));
				ret.add(new PDM.INIT(null));
			}
			data.add(new PDM.LABEL(String.format(":%d",labelCounter++), null));
			for(int i=0;i<access.inits.size();i++){
				data.add(new PDM.DATA(access.inits.get(i),null));
			}
			attrAST.attrData.put(varDef, data);
			attrAST.attrCode.put(varDef, ret);
			return ret;
		}

		@Override
		public List<PDM.CodeInstr> visit(final Init init, final Mem.Frame arg) {
			List<PDM.CodeInstr> ret = new ArrayList<PDM.CodeInstr>();
			
			//ret.addAll(init.num.accept(this, arg));
			//ret.addAll(init.value.accept(this, arg));
			//attrAST.attrCode.put(init, ret);
			return ret;
		}

		@Override
		public List<PDM.CodeInstr> visit(final ExprStmt exprStmt, final Mem.Frame arg) {
			List<PDM.CodeInstr> ret = new ArrayList<PDM.CodeInstr>();
			ret.addAll(exprStmt.expr.accept(this, arg));
			attrAST.attrCode.put(exprStmt, ret);
			return ret;
		}

		@Override
		public List<PDM.CodeInstr> visit(final AssignStmt assignStmt, final Mem.Frame arg) {
			List<PDM.CodeInstr> ret = new ArrayList<PDM.CodeInstr>();
			ret.addAll(assignStmt.srcExpr.accept(this, arg));
			List<PDM.CodeInstr> dest = assignStmt.dstExpr.accept(this, arg);
			dest.removeLast();
			ret.addAll(dest);
			ret.add(new PDM.SAVE(null));
			attrAST.attrCode.put(assignStmt, ret);
			return ret;
		}

		@Override
		public List<PDM.CodeInstr> visit(final IfStmt ifStmt, final Mem.Frame arg) {
			List<PDM.CodeInstr> ret = new ArrayList<PDM.CodeInstr>();
			int count = ifCounter;
			ifCounter++;
			ret.addAll(ifStmt.cond.accept(this, arg));
			ret.add(new PDM.NAME(String.format("ifTrue:%d" ,count), null));
			ret.add(new PDM.NAME(String.format("ifFalse:%d" ,count), null));
			ret.add(new PDM.CJMP(null));
			ret.add(new PDM.LABEL(String.format("ifTrue:%d" ,count),null));
			ret.addAll(ifStmt.thenStmts.accept(this, arg));
			ret.add(new PDM.NAME(String.format("endIf:%d" ,count), null));
			ret.add(new PDM.UJMP(null));
			ret.add(new PDM.LABEL(String.format("ifFalse:%d" ,count),null));
			ret.addAll(ifStmt.elseStmts.accept(this, arg));
			ret.add(new PDM.NAME(String.format("endIf:%d" ,count), null));
			ret.add(new PDM.UJMP(null));
			ret.add(new PDM.LABEL(String.format("endIf:%d" ,count),null));
			attrAST.attrCode.put(ifStmt, ret);
			return ret;
		}

		@Override
		public List<PDM.CodeInstr> visit(final WhileStmt whileStmt, final Mem.Frame arg) {
			List<PDM.CodeInstr> ret = new ArrayList<PDM.CodeInstr>();
			int count = whileCounter;
			whileCounter++;
			ret.add(new PDM.LABEL(String.format("whileStart:%d" ,count),null));
			ret.addAll(whileStmt.cond.accept(this, arg));
			ret.add(new PDM.NAME(String.format("whileTrue:%d" ,count), null));
			ret.add(new PDM.NAME(String.format("whileFalse:%d" ,count), null));
			ret.add(new PDM.CJMP(null));
			ret.add(new PDM.LABEL(String.format("whileTrue:%d" ,count),null));
			ret.addAll(whileStmt.stmts.accept(this, arg));
			ret.add(new PDM.NAME(String.format("whileStart:%d" ,count), null));
			ret.add(new PDM.UJMP(null));
			ret.add(new PDM.LABEL(String.format("whileFalse:%d" ,count),null));
			attrAST.attrCode.put(whileStmt, ret);
			return ret;
		}

		@Override
		public List<PDM.CodeInstr> visit(final LetStmt letStmt, final Mem.Frame arg) {
			List<PDM.CodeInstr> ret = new ArrayList<PDM.CodeInstr>();
			ret.addAll(letStmt.defs.accept(this, arg));
			ret.addAll(letStmt.stmts.accept(this, arg));
			attrAST.attrCode.put(letStmt, ret);
			return ret;
		}

		@Override
		public List<PDM.CodeInstr> visit(final AtomExpr atomExpr, final Mem.Frame arg) {
			List<PDM.CodeInstr> ret = new ArrayList<PDM.CodeInstr>();
			ArrayList<PDM.DataInstr> data = new ArrayList<PDM.DataInstr>();
			switch(atomExpr.type){
				case AtomExpr.Type.INTCONST:
					ret.add(new PDM.PUSH(Memory.decodeIntConst(atomExpr, null),null));
				break;
				case AtomExpr.Type.CHRCONST:
					ret.add(new PDM.PUSH(Memory.decodeChrConst(atomExpr, null),null));
				break;
				case  AtomExpr.Type.STRCONST:
				String name = String.format(":%d",labelCounter);
				data.add(new PDM.LABEL(name, null));
				Vector<Integer> inits = Memory.decodeStrConst(atomExpr, null);
				for(int i=0;i<inits.size();i++){
					data.add(new PDM.DATA(inits.get(i),null));
				}
				ret.add(new PDM.NAME(name,null));
				labelCounter++;
				
				break;
			}
			attrAST.attrCode.put(atomExpr, ret);
			attrAST.attrData.put(atomExpr, data);
			return ret;
		}

		@Override
		public List<PDM.CodeInstr> visit(final UnExpr unExpr, final Mem.Frame arg) {
			List<PDM.CodeInstr> ret = new ArrayList<PDM.CodeInstr>();
			ret.addAll(unExpr.expr.accept(this, arg));
			switch (unExpr.oper) {
				case NOT:
					ret.add(new PDM.OPER(PDM.OPER.Oper.NOT, null));
					break;
				case SUB:
					ret.add(new PDM.OPER(PDM.OPER.Oper.NEG, null));
					break;
				case MEMADDR:
					ret.removeLast();
					break;
				case VALUEAT:
					ret.add(new PDM.LOAD(null));
					break;
				default:
					break;
			}
			attrAST.attrCode.put(unExpr, ret);
			return ret;
		}

		@Override
		public List<PDM.CodeInstr> visit(final BinExpr binExpr, final Mem.Frame arg) {
			List<PDM.CodeInstr> ret = new ArrayList<PDM.CodeInstr>();
			ret.addAll(binExpr.fstExpr.accept(this, arg));
			ret.addAll(binExpr.sndExpr.accept(this, arg));
			switch (binExpr.oper) {
				case ADD:
					ret.add(new PDM.OPER(PDM.OPER.Oper.ADD, null));
					break;
				case SUB:
					ret.add(new PDM.OPER(PDM.OPER.Oper.SUB, null));
					break;
				case MUL:
					ret.add(new PDM.OPER(PDM.OPER.Oper.MUL, null));
					break;
				case DIV:
					ret.add(new PDM.OPER(PDM.OPER.Oper.DIV, null));
					break;
				case MOD:
					ret.add(new PDM.OPER(PDM.OPER.Oper.MOD, null));
					break;
				case AND:
					ret.add(new PDM.OPER(PDM.OPER.Oper.AND, null));
					break;
				case OR:
					ret.add(new PDM.OPER(PDM.OPER.Oper.OR, null));
					break;
				case EQU:
					ret.add(new PDM.OPER(PDM.OPER.Oper.EQU, null));
					break;
				case NEQ:
					ret.add(new PDM.OPER(PDM.OPER.Oper.NEQ, null));
					break;
				case GTH:
					ret.add(new PDM.OPER(PDM.OPER.Oper.GTH, null));
					break;
				case LTH:
					ret.add(new PDM.OPER(PDM.OPER.Oper.LTH, null));
					break;
				case GEQ:
					ret.add(new PDM.OPER(PDM.OPER.Oper.GEQ, null));
					break;
				case LEQ:
					ret.add(new PDM.OPER(PDM.OPER.Oper.LEQ, null));
					break;


				default:
					break;
			}
			attrAST.attrCode.put(binExpr, ret);
			return ret;
		}

		@Override
		public List<PDM.CodeInstr> visit(final VarExpr varExpr, final Mem.Frame arg) {
			List<PDM.CodeInstr> ret = new ArrayList<PDM.CodeInstr>();
			Mem.Access access = attrAST.attrVarAccess.get(attrAST.attrDef.get(varExpr));
			if(access != null){
				if(access instanceof Mem.AbsAccess){
					ret.add(new PDM.NAME(varExpr.name, null));
					ret.add(new PDM.LOAD(null));
				}
				else{
					ret.add(new PDM.REGN(PDM.REGN.Reg.FP,null));
					for (int i = 0; i < arg.depth - ((Mem.RelAccess) access).depth; i++)
						ret.add(new PDM.LOAD(null));
					ret.add(new PDM.PUSH(((RelAccess)access).offset, null));
					ret.add(new PDM.OPER(PDM.OPER.Oper.ADD, null));
					ret.add(new PDM.LOAD(null));
				}
			}
			else{
				access = attrAST.attrParAccess.get(attrAST.attrDef.get(varExpr));
				ret.add(new PDM.REGN(PDM.REGN.Reg.FP,null));
				for (int i = 0; i < arg.depth - ((Mem.RelAccess) access).depth; i++)
					ret.add(new PDM.LOAD(null));
				ret.add(new PDM.PUSH(((RelAccess)access).offset, null));
				ret.add(new PDM.OPER(PDM.OPER.Oper.ADD, null));
				ret.add(new PDM.LOAD(null));
			}
			attrAST.attrCode.put(varExpr, ret);
			return ret;
		}

		@Override
		public List<PDM.CodeInstr> visit(final CallExpr callExpr, final Mem.Frame arg) {
			AST.FunDef funDef = (AST.FunDef) attrAST.attrDef.get(callExpr);
			Mem.Frame funDefFrame = attrAST.attrFrame.get(funDef);
			List<PDM.CodeInstr> ret = new ArrayList<PDM.CodeInstr>();
			for(int i = callExpr.args.size()-1; i>= 0;i--){
				ret.addAll(callExpr.args.get(i).accept(this, arg));
			}
			//ret.addAll(callExpr.args.accept(this, arg));
			/* 
			String name = "";
			String scope[] = arg.name.split("\\.");
			for(int i=0;i<funDefFrame.depth-1;i++)
				name+=scope[i] + ".";
			name+=callExpr.name;
			*/
			String name = "";
			if(functionNames.get(funDef) == null)
				name=callExpr.name;
			else
				name = functionNames.get(funDef);
			ret.add(new PDM.REGN(PDM.REGN.Reg.FP,null));
			
			for(int i= 0;i< arg.depth - funDefFrame.depth + 1;i++)
				ret.add(new PDM.LOAD(null));
				
			//ret.add(new PDM.LOAD(null));
			ret.add(new PDM.NAME(name, null));
			ret.add(new PDM.CALL(arg,null));
			attrAST.attrCode.put(callExpr, ret);
			return ret;
		}

		}

	}

	/**
	 * Generator seznama ukazov, ki predstavljajo kodo programa.
	 */
	public static class CodeSegmentGenerator {

		/**
		 * Abstraktno sintaksno drevo z dodanimi atributi izracuna pomnilniske
		 * predstavitve.
		 */
		private final AttrAST attrAST;

		/** Seznam ukazov za inicializacijo staticnih spremenljivk. */
		private final Vector<PDM.CodeInstr> codeInitSegment = new Vector<PDM.CodeInstr>();

		/** Seznam ukazov funkcij. */
		private final Vector<PDM.CodeInstr> codeFunsSegment = new Vector<PDM.CodeInstr>();

		/** Klicni zapis funkcije {@code main}. */
		private Mem.Frame main = null;

		/**
		 * Ustvari nov generator seznama ukazov, ki predstavljajo kodo programa.
		 *
		 * @param attrAST Abstraktno sintaksno drevo z dodanimi atributi izracuna
		 *                pomnilniske predstavitve.
		 */
		public CodeSegmentGenerator(final AttrAST attrAST) {
			this.attrAST = attrAST;
		}

		/**
		 * Izracuna seznam ukazov, ki predstavljajo kodo programa.
		 * 
		 * @return Seznam ukazov, ki predstavljajo kodo programa.
		 */
		public List<PDM.CodeInstr> codeSegment() {
			attrAST.ast.accept(new Generator(), null);
			codeInitSegment.addLast(new PDM.PUSH(0, null));
			codeInitSegment.addLast(new PDM.NAME("main", null));
			codeInitSegment.addLast(new PDM.CALL(main, null));
			codeInitSegment.addLast(new PDM.PUSH(0, null));
			codeInitSegment.addLast(new PDM.NAME("exit", null));
			codeInitSegment.addLast(new PDM.CALL(null, null));
			final Vector<PDM.CodeInstr> codeSegment = new Vector<PDM.CodeInstr>();
			codeSegment.addAll(codeInitSegment);
			codeSegment.addAll(codeFunsSegment);
			return Collections.unmodifiableList(codeSegment);
		}

		/**
		 * Obiskovalec, ki izracuna seznam ukazov, ki predstavljajo kodo programa.
		 */
		private class Generator implements AST.FullVisitor<Object, Object> {

			@SuppressWarnings({ "doclint:missing" })
			public Generator() {
			}

			@Override
			public Object visit(final AST.FunDef funDef, final Object arg) {
				if (funDef.stmts.size() == 0)
					return null;
				List<PDM.CodeInstr> code = attrAST.attrCode.get(funDef);
				codeFunsSegment.addAll(code);
				funDef.pars.accept(this, arg);
				funDef.stmts.accept(this, arg);
				switch (funDef.name) {
				case "main" -> main = attrAST.attrFrame.get(funDef);
				}
				return null;
			}

			@Override
			public Object visit(final AST.VarDef varDef, final Object arg) {
				switch (attrAST.attrVarAccess.get(varDef)) {
				case Mem.AbsAccess __: {
					List<PDM.CodeInstr> code = attrAST.attrCode.get(varDef);
					codeInitSegment.addAll(code);
					break;
				}
				case Mem.RelAccess __: {
					break;
				}
				default:
					throw new Report.InternalError();
				}
				return null;
			}

		}

	}

	/**
	 * Generator seznama ukazov, ki predstavljajo podatke programa.
	 */
	public static class DataSegmentGenerator {

		/**
		 * Abstraktno sintaksno drevo z dodanimi atributi izracuna pomnilniske
		 * predstavitve.
		 */
		private final AttrAST attrAST;

		/** Seznam ukazov, ki predstavljajo podatke programa. */
		private final Vector<PDM.DataInstr> dataSegment = new Vector<PDM.DataInstr>();

		/**
		 * Ustvari nov generator seznama ukazov, ki predstavljajo podatke programa.
		 *
		 * @param attrAST Abstraktno sintaksno drevo z dodanimi atributi izracuna
		 *                pomnilniske predstavitve.
		 */
		public DataSegmentGenerator(final AttrAST attrAST) {
			this.attrAST = attrAST;
		}

		/**
		 * Izracuna seznam ukazov, ki predstavljajo podatke programa.
		 * 
		 * @return Seznam ukazov, ki predstavljajo podatke programa.
		 */
		public List<PDM.DataInstr> dataSegment() {
			attrAST.ast.accept(new Generator(), null);
			return Collections.unmodifiableList(dataSegment);
		}

		/**
		 * Obiskovalec, ki izracuna seznam ukazov, ki predstavljajo podatke programa.
		 */
		private class Generator implements AST.FullVisitor<Object, Object> {

			@SuppressWarnings({ "doclint:missing" })
			public Generator() {
			}

			@Override
			public Object visit(final AST.VarDef varDef, final Object arg) {
				List<PDM.DataInstr> data = attrAST.attrData.get(varDef);
				if (data != null)
					dataSegment.addAll(data);
				varDef.inits.accept(this, arg);
				return null;
			}

			@Override
			public Object visit(final AST.AtomExpr atomExpr, final Object arg) {
				List<PDM.DataInstr> data = attrAST.attrData.get(atomExpr);
				if (data != null)
					dataSegment.addAll(data);
				return null;
			}

		}

	}

	// --- ZAGON ---

	/**
	 * Zagon izracuna pomnilniske predstavitve kot samostojnega programa.
	 * 
	 * @param cmdLineArgs Argumenti v ukazni vrstici.
	 */
	public static void main(final String[] cmdLineArgs) {
		System.out.println("This is PINS'24 compiler (code generation):");

		try {
			if (cmdLineArgs.length == 0)
				throw new Report.Error("No source file specified in the command line.");
			if (cmdLineArgs.length > 1)
				Report.warning("Unused arguments in the command line.");

			try (SynAn synAn = new SynAn(cmdLineArgs[0])) {
				// abstraktna sintaksa:
				final Abstr.AttrAST abstrAttrAST = Abstr.constructAST(synAn);
				// semanticna analiza:
				final SemAn.AttrAST semanAttrAST = SemAn.analyze(abstrAttrAST);
				// pomnilniska predstavitev:
				final Memory.AttrAST memoryAttrAST = Memory.organize(semanAttrAST);
				// generiranje kode:
				final CodeGen.AttrAST codegenAttrAST = CodeGen.generate(memoryAttrAST);

				(new AST.Logger(codegenAttrAST)).log();
				{
					int addr = 0;
					final List<PDM.CodeInstr> codeSegment = (new CodeSegmentGenerator(codegenAttrAST)).codeSegment();
					{
						System.out.println("\n\033[1mCODE SEGMENT:\033[0m");
						for (final PDM.CodeInstr instr : codeSegment) {
							System.out.printf("%8d [%s] %s\n", addr, instr.size(),
									(instr instanceof PDM.LABEL ? "" : "  ") + instr.toString());
							addr += instr.size();
						}
					}
					final List<PDM.DataInstr> dataSegment = (new DataSegmentGenerator(codegenAttrAST)).dataSegment();
					{
						System.out.println("\n\033[1mDATA SEGMENT:\033[0m");
						for (final PDM.DataInstr instr : dataSegment) {
							System.out.printf("%8d [%s] %s\n", addr, (instr instanceof PDM.SIZE) ? " " : instr.size(),
									(instr instanceof PDM.LABEL ? "" : "  ") + instr.toString());
							addr += instr.size();
						}
					}
					System.out.println();
				}
			}

			// Upajmo, da kdaj pridemo to te tocke.
			// A zavedajmo se sledecega:
			// 1. Prevod je zaradi napak v programu lahko napacen :-o
			// 2. Izvorni program se zdalec ni tisto, kar je programer hotel, da bi bil ;-)
			Report.info("Done.");
		} catch (Report.Error error) {
			// Izpis opisa napake.
			System.err.println(error.getMessage());
			System.exit(1);
		}
	}

}
