package immersive_aircraft.backport.sync;

public final class DataParameter<T> {

    final int id;
    final Class<T> type;

    DataParameter(int id, Class<T> type) {
        this.id = id;
        this.type = type;
    }
}
