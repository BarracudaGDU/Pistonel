package androidx.test.espresso;
public class IdlingRegistry{static IdlingRegistry i=new IdlingRegistry();public static IdlingRegistry getInstance(){return i;}public java.util.Collection<IdlingResource> getResources(){return new java.util.ArrayList<>();}public java.util.Collection<android.os.Looper> getLoopers(){return new java.util.ArrayList<>();}}
