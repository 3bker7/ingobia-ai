#!/usr/bin/env bash
# The six names the corpus actually says, in the emulator's address book.
#
# MAIN, 22 December: the corpus number he has was measured on the mirror, and one of his eight families is «أسماء».
# On an emulator with no contacts at all, every row that names a person asks «مين؟» — which is the right answer on an
# empty phone and says nothing about the app. So the phone is given the names the corpus uses, and the damaged
# spellings (طاررق، هديير، طرق…) are deliberately NOT seeded: a name one letter off must ask, and that is the point of
# those rows.
#
# The names are the clean ones the mirror itself counts as «the phone has this name» (tools/PathHeld's cleanNames):
# هدير، طارق، نور, and the three the app reads as family words.
set -e
export MSYS_NO_PATHCONV=1

PKG=ai.ingobia.voice
adb shell pm grant $PKG android.permission.READ_CONTACTS || { echo 'FAILED: READ_CONTACTS was not granted'; exit 1; }

seed() {
  name=$1
  number=$2
  adb shell content insert --uri content://com.android.contacts/raw_contacts \
    --bind account_type:s:com.google --bind account_name:s:ingobia-corpus > /dev/null
  rid=$(adb shell content query --uri content://com.android.contacts/raw_contacts --projection _id \
        | tail -1 | sed 's/.*_id=\([0-9]*\).*/\1/')
  if [ -z "$rid" ]; then echo "FAILED: no raw contact id for $name"; exit 1; fi
  adb shell content insert --uri content://com.android.contacts/data \
    --bind raw_contact_id:i:$rid --bind mimetype:s:vnd.android.cursor.item/name --bind data1:s:"$name" > /dev/null
  adb shell content insert --uri content://com.android.contacts/data \
    --bind raw_contact_id:i:$rid --bind mimetype:s:vnd.android.cursor.item/phone_v2 \
    --bind data1:s:"$number" --bind data2:i:1 > /dev/null
  echo "seeded: $name -> $number (raw contact $rid)"
}

seed "هدير" "+201000000001"
seed "طارق" "+201000000002"
seed "نور" "+201000000003"
seed "ابني" "+201000000004"
seed "بنتي" "+201000000005"
seed "مراتي" "+201000000006"

# the count is the evidence: a seeding step that printed only its own success would prove nothing
COUNT=$(adb shell content query --uri content://com.android.contacts/raw_contacts --projection _id | grep -c '_id=' || true)
echo "CONTACTS ON THE PHONE: $COUNT"
if [ "$COUNT" -lt 6 ]; then echo 'FAILED: the address book did not take the six names'; exit 1; fi
# The names, read the way the app reads them: a phone row with a name beside it. The first version asked
# content://com.android.contacts/data with a quoted --where, and adb ate the quotes: the provider answered
# «Error while accessing provider:com.android.contacts», the count came out 0, and the run went ahead with six raw
# contacts and no names - which is why the whole «أسماء» family asked «مين؟» (run 50989185193, 22 December). No
# where clause this time, and a count of zero stops the run instead of being printed.
adb shell content query --uri content://com.android.contacts/data/phones --projection display_name:data1 > /tmp/names.txt || true
NAMES=$(grep -c 'data1=' /tmp/names.txt || true)
echo "NAMES IN THE ADDRESS BOOK: $NAMES"
cat /tmp/names.txt
if [ "$NAMES" -lt 6 ]; then echo 'FAILED: the address book has no names for the six contacts'; exit 1; fi
