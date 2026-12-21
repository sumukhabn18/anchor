package com.anchor.focus;
import android.content.Context;
/** Real production stores, tested with isolated in-memory SharedPreferences. */
public final class RealmStoreMigrationTest {
    private static void yes(boolean value,String label){if(!value)throw new AssertionError(label);}
    public static void main(String[] args){
        int checks=0;
        Context context=new Context();
        TaskStore.reset(240);
        // After V22 the historical earned focus is still 2,400 points, but V23 starts empty.
        TaskStore.prefs(context).edit().putString(RealmGameStore.LEGACY_LEVELS,"4,0,0,0,0,0,0,0").commit();
        yes(RealmGameStore.validLegacyBackup("4,0,0,0,0,0,0,0",240),"archived levels rejected");checks++;
        yes(!RealmGameStore.validLegacyBackup("8,0,0,0,0,0,0,0",240),"invalid old levels");checks++;
        yes(RealmGameStore.levels(context)[0]==0,"legacy stages wrongly applied to fresh v23 city");checks++;
        yes(RealmGameStore.balance(context)==2400,"historical focus lost");checks++;
        yes(RealmGameStore.upgrade(context,1)==RealmGameStore.Result.LOCKED,"future city bypass");checks++;
        yes(RealmGameStore.upgrade(context,0)==RealmGameStore.Result.SUCCESS,"first city upgrade failed");checks++;
        yes(RealmGameStore.levels(context)[0]==1,"purchase not persisted");checks++;
        int expected=2400-RealmCatalog.cost(0,0);
        yes(RealmGameStore.balance(context)==expected,"incorrect debit");checks++;
        yes(RealmGameStore.balance(context)+RealmGameStore.spent(context)==RealmGameStore.earned(context),"balance drift");checks++;
        yes(RealmGameStore.validBackup(RealmGameStore.backupLevels(context),TaskStore.creditMinutes),"backup rejected");checks++;
        yes(!RealmGameStore.validBackup("12,1,0,0,0,0,0,0,0,0,0,0",TaskStore.creditMinutes),"nonsequential backup accepted");checks++;
        yes(RealmDecorStore.validBackup(RealmDecorStore.EMPTY),"empty decorations rejected");checks++;
        yes(RealmDecorStore.validLegacyBackup("1,0,0,0,0,0,0,0"),"old decorations rejected");checks++;
        yes(!RealmDecorStore.toggle(context,0,7),"advanced decor should be locked");checks++;
        // Grant sufficient completed focus; stages still require explicit, paid action.
        TaskStore.creditMinutes=10000;
        while(RealmGameStore.levels(context)[0]<4){yes(RealmGameStore.upgrade(context,0)==RealmGameStore.Result.SUCCESS,"district unlock failed");checks++;}
        yes(RealmDecorStore.toggle(context,0,7),"decor could not be added");checks++;
        yes((RealmDecorStore.get(context,0)&128)!=0,"decor was not saved");checks++;
        int before=RealmGameStore.balance(context);
        yes(RealmDecorStore.toggle(context,0,7),"decor could not be removed");checks++;
        yes(RealmDecorStore.get(context,0)==0,"removed decor still visible");checks++;
        yes(before==RealmGameStore.balance(context),"cosmetic removal changed currency");checks++;
        yes("4,0,0,0,0,0,0,0".equals(TaskStore.prefs(context).getString(RealmGameStore.LEGACY_LEVELS,"")),"V22 archive erased");checks++;
        // A v37 installation saves exactly 12 integers. v38 must append a zero
        // without resetting any earlier construction or forcing a clean install.
        String oldAllTwelve="12,12,12,12,12,12,12,12,12,12,12,12";
        TaskStore.creditMinutes=100000;
        yes(RealmGameStore.validBackup(oldAllTwelve,TaskStore.creditMinutes),"v37 12-realm backup rejected");checks++;
        TaskStore.prefs(context).edit().putString(RealmGameStore.LEVELS,oldAllTwelve).commit();
        yes(RealmGameStore.levels(context).length==13,"v37 save did not expand");checks++;
        yes(RealmGameStore.current(context)==12,"hidden world did not unlock after the old twelve");checks++;
        yes(RealmGameStore.completed(context)==12,"old twelve worlds not retained");checks++;
        yes(RealmGameStore.levels(context)[12]==0,"new world must begin empty");checks++;
        yes(RealmGameStore.backupLevels(context).split(",").length==13,"canonical export must include 13th world");checks++;
        String oldDecorations="3,0,0,0,0,0,0,0,0,0,0,0";
        TaskStore.prefs(context).edit().putString(RealmDecorStore.KEY,oldDecorations).commit();
        yes(RealmDecorStore.validBackup(oldDecorations),"v37 decoration backup rejected");checks++;
        yes(RealmDecorStore.get(context,0)==3,"v37 decoration state lost");checks++;
        yes(RealmGameStore.upgrade(context,12)==RealmGameStore.Result.SUCCESS,"post-migration Aether upgrade failed");checks++;
        int[] afterAether=RealmGameStore.levels(context);
        yes(afterAether[0]==12 && afterAether[11]==12 && afterAether[12]==1,"new stage changed earlier realms");checks++;
        yes(TaskStore.prefs(context).getString(RealmGameStore.LEVELS,"").split(",").length==13,
            "first Aether purchase did not persist canonical 13-entry ledger");checks++;
        // v47: damaged progress must be preserved before anything can overwrite it.
        String damaged="12,12,x,0,0,0,0,0,0,0,0,0,0";
        TaskStore.prefs(context).edit().putString(RealmGameStore.LEVELS,damaged).commit();
        yes(DataGuard.allZero(RealmGameStore.levels(context)),"damaged ledger should read as empty");checks++;
        yes(damaged.equals(TaskStore.prefs(context).getString(RealmGameStore.LEVELS+"_recovery_copy","")),"damaged ledger not preserved");checks++;
        RealmGameStore.upgrade(context,0);
        yes(damaged.equals(TaskStore.prefs(context).getString(RealmGameStore.LEVELS+"_recovery_copy","")),"recovery copy overwritten by a later save");checks++;
        TaskStore.reset(0);
        RealmGameStore.levels(context);
        yes(!TaskStore.prefs(context).contains(RealmGameStore.LEVELS+"_recovery_copy"),"genuine empty state wrongly flagged as damaged");checks++;
        System.out.println("PASS "+checks+" saved-ledger, v22-to-v23 migration, backup and decoration checks");
    }
}
