package dev.rikunode.futatabi.ui;

import android.app.Activity;
import android.view.MotionEvent;
import android.view.View;
import dev.rikunode.futatabi.imageng.ImageNgInlineRows;
import dev.rikunode.futatabi.settings.SettingsSearch;

/** One embedding hook set shared by independently selectable UI patches. */
public final class FlutterUiHooks {
    private FlutterUiHooks(){}
    public static void semanticsUpdated(Object provider){
        ImageNgInlineRows.semanticsUpdated(provider);
        SettingsSearch.semanticsUpdated(provider);
    }
    public static void flutterTouch(View view,MotionEvent event){SettingsSearch.flutterTouch(view,event);}
    public static void flutterAction(Object provider,int nodeId,int action){SettingsSearch.flutterAction(provider,nodeId,action);}
    public static void backStart(Activity a){ImageNgInlineRows.backStart(a);SettingsSearch.backStart(a);}
    public static void backEnd(Activity a){ImageNgInlineRows.backStart(a);SettingsSearch.backEnd(a);}
}
