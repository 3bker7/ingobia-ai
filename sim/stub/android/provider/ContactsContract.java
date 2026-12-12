package android.provider;

import android.net.Uri;

/** Only the names and columns the contact lookup reads. */
public final class ContactsContract {
    public static final class CommonDataKinds {
        public static final class Phone {
            public static final Uri CONTENT_URI = Uri.parse("content://com.android.contacts/data/phones");
            public static final String DISPLAY_NAME = "display_name";
            public static final String NUMBER = "data1";
        }
    }
    public static final class PhoneLookup {
        public static final Uri CONTENT_FILTER_URI = Uri.parse("content://com.android.contacts/phone_lookup");
        public static final String DISPLAY_NAME = "display_name";
    }
}
