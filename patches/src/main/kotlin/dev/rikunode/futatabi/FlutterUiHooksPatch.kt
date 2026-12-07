package dev.rikunode.futatabi

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import com.android.tools.smali.dexlib2.Opcode
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch

internal val flutterUiHooks=bytecodePatch {
    extendWith("extensions/futatter.mpe")
    execute {
        val hook = "Ldev/rikunode/futatabi/ui/FlutterUiHooks;"
        val bridge = mutableClassDefByOrNull("Lio/flutter/view/h;")
            ?: throw PatchException("futatabi: Flutter semantics bridge missing")
        val update = bridge.methods.singleOrNull {
            it.name=="d0" && it.returnType=="V" && it.parameterTypes.map { p->p.toString() }==
                listOf("Ljava/nio/ByteBuffer;","[Ljava/lang/String;","[Ljava/nio/ByteBuffer;")
        } ?: throw PatchException("futatabi: Flutter semantics update missing")
        val returns=update.implementation?.instructions?.toList()?.mapIndexedNotNull { i,x->if(x.opcode==Opcode.RETURN_VOID)i else null }
            ?: throw PatchException("futatabi: Flutter semantics code missing")
        if(returns.isEmpty())throw PatchException("futatabi: Flutter semantics return missing")
        // Replace the return instruction itself: existing branch labels must target the hook.
        for(i in returns.asReversed()){
            update.replaceInstruction(i,"invoke-static/range {p0 .. p0}, $hook->semanticsUpdated(Ljava/lang/Object;)V")
            update.addInstruction(i+1,"return-void")
        }
        val action=bridge.methods.singleOrNull {
            it.name=="performAction"&&it.returnType=="Z"&&it.parameterTypes.map { p->p.toString() }==listOf("I","I","Landroid/os/Bundle;")
        } ?: throw PatchException("futatabi: Flutter semantics action missing")
        action.addInstructions(0,"invoke-static/range {p0 .. p2}, $hook->flutterAction(Ljava/lang/Object;II)V")
        val view=mutableClassDefByOrNull("LG5/A;")?:throw PatchException("futatabi: FlutterView missing")
        val touch=view.methods.singleOrNull {
            it.name=="onTouchEvent"&&it.returnType=="Z"&&it.parameterTypes.map { p->p.toString() }==listOf("Landroid/view/MotionEvent;")
        }?:throw PatchException("futatabi: Flutter touch handler missing")
        touch.addInstructions(0,"invoke-static/range {p0 .. p1}, $hook->flutterTouch(Landroid/view/View;Landroid/view/MotionEvent;)V")
        val activity=mutableClassDefByOrNull("LG5/i;")?:throw PatchException("futatabi: FlutterActivity missing")
        for((name,params,callback) in listOf(
            Triple("R",listOf("Landroid/window/BackEvent;"),"backStart"),
            Triple("F",emptyList<String>(),"backEnd"),
            Triple("G",emptyList<String>(),"backEnd"),
            Triple("onBackPressed",emptyList<String>(),"backEnd")
        )){
            val method=activity.methods.singleOrNull { it.name==name&&it.returnType=="V"&&it.parameterTypes.map { p->p.toString() }==params }
                ?:throw PatchException("futatabi: Flutter back handler $name missing")
            method.addInstructions(0,"invoke-static/range {p0 .. p0}, $hook->$callback(Landroid/app/Activity;)V")
        }
    }
}
