package android.content;
/** JVM-only test stub for atomic local save checks. */
public interface SharedPreferences {
    String getString(String key,String def);
    default boolean contains(String key){return getString(key,null)!=null;}
    Editor edit();
    interface Editor {Editor putString(String key,String value);boolean commit();
        default Editor putLong(String key,long value){return putString(key,Long.toString(value));}
        default void apply(){commit();}}
}
