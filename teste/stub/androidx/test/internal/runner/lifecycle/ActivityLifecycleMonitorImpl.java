package androidx.test.internal.runner.lifecycle;
import androidx.test.runner.lifecycle.*;import android.app.Activity;import java.util.*;
public class ActivityLifecycleMonitorImpl implements ActivityLifecycleMonitor{Map<Activity,Stage> m=new WeakHashMap<>();List<ActivityLifecycleCallback> l=new ArrayList<>();
public void addLifecycleCallback(ActivityLifecycleCallback c){l.add(c);}public void removeLifecycleCallback(ActivityLifecycleCallback c){l.remove(c);}public Stage getLifecycleStageOf(Activity a){return m.get(a);}
public Collection<Activity> getActivitiesInStage(Stage s){List<Activity> o=new ArrayList<>();for(var e:m.entrySet())if(e.getValue()==s)o.add(e.getKey());return o;}
public void signalLifecycleChange(Stage s,Activity a){m.put(a,s);for(var c:new ArrayList<>(l))c.onActivityLifecycleChanged(a,s);}}
