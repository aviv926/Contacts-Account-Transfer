package dev.contacttransfer;

import android.provider.ContactsContract;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Maps the Android Contacts Provider's supported fields to and from vCard. */
public final class ContactVCardMapper {
    private ContactVCardMapper() { }

    public static final class ImportContact {
        public final List<VCardModel.DataRow> rows;
        public final byte[] photoBytes;
        public final List<String> unmatchedCategories;
        ImportContact(List<VCardModel.DataRow> rows, byte[] photoBytes, List<String> unmatchedCategories) {
            this.rows = Collections.unmodifiableList(new ArrayList<>(rows));
            this.photoBytes = photoBytes == null ? null : photoBytes.clone();
            this.unmatchedCategories = Collections.unmodifiableList(new ArrayList<>(unmatchedCategories));
        }
    }

    public static ImportContact toDataRows(VCardModel.Card card, Map<String, Long> destinationGroupIds) {
        List<VCardModel.DataRow> rows = new ArrayList<>();
        List<String> unmatched = new ArrayList<>();
        Map<String, String> labels = groupedLabels(card);
        byte[] photo = null;
        for (VCardModel.Property p : card.properties) {
            String n = p.name;
            if (n.equals("PHOTO")) { if (p.binaryValue != null) photo = p.binaryValue.clone(); continue; }
            if (n.equals("FN")) { add(rows, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE, ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, p.value); continue; }
            if (n.equals("N")) {
                List<String> c = p.components;
                row(rows, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
                        ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME, at(c,0),
                        ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME, at(c,1),
                        ContactsContract.CommonDataKinds.StructuredName.MIDDLE_NAME, at(c,2),
                        ContactsContract.CommonDataKinds.StructuredName.PREFIX, at(c,3),
                        ContactsContract.CommonDataKinds.StructuredName.SUFFIX, at(c,4)); continue;
            }
            if (n.equals("TEL")) { typed(rows,p, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE, ContactsContract.CommonDataKinds.Phone.NUMBER, phoneType(p), ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.LABEL, ContactsContract.CommonDataKinds.Phone.IS_PRIMARY, p.value, labels, phoneCustomLabel(p)); continue; }
            if (n.equals("EMAIL")) { typed(rows,p, ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE, ContactsContract.CommonDataKinds.Email.ADDRESS, emailType(p), ContactsContract.CommonDataKinds.Email.TYPE, ContactsContract.CommonDataKinds.Email.LABEL, ContactsContract.CommonDataKinds.Email.IS_PRIMARY, p.value, labels, emailCustomLabel(p)); continue; }
            if (n.equals("ADR")) {
                List<String> c=p.components; Map<String,Object> v=new LinkedHashMap<>();
                put(v, ContactsContract.CommonDataKinds.StructuredPostal.FORMATTED_ADDRESS,p.value);
                put(v, ContactsContract.CommonDataKinds.StructuredPostal.POBOX,at(c,0)); put(v, ContactsContract.CommonDataKinds.StructuredPostal.NEIGHBORHOOD,at(c,1));
                put(v, ContactsContract.CommonDataKinds.StructuredPostal.STREET,at(c,2)); put(v, ContactsContract.CommonDataKinds.StructuredPostal.CITY,at(c,3));
                put(v, ContactsContract.CommonDataKinds.StructuredPostal.REGION,at(c,4)); put(v, ContactsContract.CommonDataKinds.StructuredPostal.POSTCODE,at(c,5)); put(v, ContactsContract.CommonDataKinds.StructuredPostal.COUNTRY,at(c,6));
                addressType(v,p); preference(v,p,ContactsContract.CommonDataKinds.StructuredPostal.IS_PRIMARY); label(v,p,labels);
                if(!v.isEmpty()) rows.add(new VCardModel.DataRow(ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE,v)); continue;
            }
            if (n.equals("ORG")) { List<String> c=p.components; add(rows,ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE, ContactsContract.CommonDataKinds.Organization.COMPANY,at(c,0),ContactsContract.CommonDataKinds.Organization.DEPARTMENT,at(c,1)); continue; }
            if (n.equals("TITLE")) { add(rows,ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE,ContactsContract.CommonDataKinds.Organization.TITLE,p.value); continue; }
            if (n.equals("ROLE")) { add(rows,ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE,ContactsContract.CommonDataKinds.Organization.JOB_DESCRIPTION,p.value); continue; }
            if (n.equals("NOTE")) { add(rows,ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE,ContactsContract.CommonDataKinds.Note.NOTE,p.value); continue; }
            if (n.equals("BDAY") || n.equals("ANNIVERSARY")) { add(rows,ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE,ContactsContract.CommonDataKinds.Event.START_DATE,p.value,ContactsContract.CommonDataKinds.Event.TYPE,n.equals("BDAY")?ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY:ContactsContract.CommonDataKinds.Event.TYPE_ANNIVERSARY); continue; }
            if (n.equals("NICKNAME")) { add(rows,ContactsContract.CommonDataKinds.Nickname.CONTENT_ITEM_TYPE,ContactsContract.CommonDataKinds.Nickname.NAME,p.value,ContactsContract.CommonDataKinds.Nickname.TYPE,ContactsContract.CommonDataKinds.Nickname.TYPE_DEFAULT); continue; }
            if (n.equals("URL")) { typed(rows,p,ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE,ContactsContract.CommonDataKinds.Website.URL,websiteType(p),ContactsContract.CommonDataKinds.Website.TYPE,ContactsContract.CommonDataKinds.Website.LABEL, null,p.value,labels,websiteCustomLabel(p)); continue; }
            if (n.equals("RELATED")) { typed(rows,p,ContactsContract.CommonDataKinds.Relation.CONTENT_ITEM_TYPE,ContactsContract.CommonDataKinds.Relation.NAME,relationType(p),ContactsContract.CommonDataKinds.Relation.TYPE,ContactsContract.CommonDataKinds.Relation.LABEL,null,p.value,labels,relationCustomLabel(p)); continue; }
            if (n.equals("IMPP")) { mapImpp(rows,p); continue; }
            if (n.equals("CATEGORIES")) {
                List<String> categories = p.listValues.isEmpty() ? commaValues(p.value) : p.listValues;
                for(String category: categories) { Long id=findGroup(destinationGroupIds,category); if(id==null) unmatched.add(category); else add(rows,ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE,ContactsContract.CommonDataKinds.GroupMembership.GROUP_ROW_ID,id); }
            }
        }
        return new ImportContact(rows,photo,unmatched);
    }

    public static VCardModel.Card fromDataRows(List<VCardModel.DataRow> rows, Map<Long,String> sourceGroupNames, byte[] fullSizePhoto) {
        return fromDataRows(rows, sourceGroupNames, fullSizePhoto, null);
    }

    public static VCardModel.Card fromDataRows(List<VCardModel.DataRow> rows, Map<Long,String> sourceGroupNames, byte[] fullSizePhoto, String photoMediaType) {
        List<VCardModel.Property> out=new ArrayList<>();
        int groupIndex=0;
        for(VCardModel.DataRow r:rows) {
            Map<String,Object> v=r.values; String m=r.mimeType;
            if(eq(m,ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)) {
                String family=s(v,ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME), given=s(v,ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME), middle=s(v,ContactsContract.CommonDataKinds.StructuredName.MIDDLE_NAME), prefix=s(v,ContactsContract.CommonDataKinds.StructuredName.PREFIX), suffix=s(v,ContactsContract.CommonDataKinds.StructuredName.SUFFIX);
                if(any(family,given,middle,prefix,suffix)) out.add(struct("N",Arrays.asList(n(family),n(given),n(middle),n(prefix),n(suffix))));
                String display=s(v,ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME); if(display!=null) prop(out,"FN",display);
            } else if(eq(m,ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)) groupIndex=emitTyped(out,"TEL",v,ContactsContract.CommonDataKinds.Phone.NUMBER,ContactsContract.CommonDataKinds.Phone.TYPE,ContactsContract.CommonDataKinds.Phone.LABEL,phoneName(),null,groupIndex);
            else if(eq(m,ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE)) groupIndex=emitTyped(out,"EMAIL",v,ContactsContract.CommonDataKinds.Email.ADDRESS,ContactsContract.CommonDataKinds.Email.TYPE,ContactsContract.CommonDataKinds.Email.LABEL,emailName(),null,groupIndex);
            else if(eq(m,ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE)) {
                List<String> c=Arrays.asList(n(s(v,ContactsContract.CommonDataKinds.StructuredPostal.POBOX)),n(s(v,ContactsContract.CommonDataKinds.StructuredPostal.NEIGHBORHOOD)),n(s(v,ContactsContract.CommonDataKinds.StructuredPostal.STREET)),n(s(v,ContactsContract.CommonDataKinds.StructuredPostal.CITY)),n(s(v,ContactsContract.CommonDataKinds.StructuredPostal.REGION)),n(s(v,ContactsContract.CommonDataKinds.StructuredPostal.POSTCODE)),n(s(v,ContactsContract.CommonDataKinds.StructuredPostal.COUNTRY)));
                groupIndex=emitTyped(out,"ADR",v,ContactsContract.CommonDataKinds.StructuredPostal.FORMATTED_ADDRESS,ContactsContract.CommonDataKinds.StructuredPostal.TYPE,ContactsContract.CommonDataKinds.StructuredPostal.LABEL,postalName(),c,groupIndex);
            } else if(eq(m,ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE)) { String co=s(v,ContactsContract.CommonDataKinds.Organization.COMPANY), dep=s(v,ContactsContract.CommonDataKinds.Organization.DEPARTMENT), title=s(v,ContactsContract.CommonDataKinds.Organization.TITLE), role=s(v,ContactsContract.CommonDataKinds.Organization.JOB_DESCRIPTION); if(any(co,dep)) out.add(struct("ORG",Arrays.asList(n(co),n(dep)))); if(title!=null)prop(out,"TITLE",title); if(role!=null)prop(out,"ROLE",role); }
            else if(eq(m,ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE)) prop(out,"NOTE",s(v,ContactsContract.CommonDataKinds.Note.NOTE));
            else if(eq(m,ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE)) { String date=s(v,ContactsContract.CommonDataKinds.Event.START_DATE); Object t=v.get(ContactsContract.CommonDataKinds.Event.TYPE); if(date!=null) prop(out,number(t)==ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY?"BDAY":"ANNIVERSARY",date); }
            else if(eq(m,ContactsContract.CommonDataKinds.Nickname.CONTENT_ITEM_TYPE)) prop(out,"NICKNAME",s(v,ContactsContract.CommonDataKinds.Nickname.NAME));
            else if(eq(m,ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE)) groupIndex=emitTyped(out,"URL",v,ContactsContract.CommonDataKinds.Website.URL,ContactsContract.CommonDataKinds.Website.TYPE,ContactsContract.CommonDataKinds.Website.LABEL,websiteName(),null,groupIndex);
            else if(eq(m,ContactsContract.CommonDataKinds.Relation.CONTENT_ITEM_TYPE)) groupIndex=emitTyped(out,"RELATED",v,ContactsContract.CommonDataKinds.Relation.NAME,ContactsContract.CommonDataKinds.Relation.TYPE,ContactsContract.CommonDataKinds.Relation.LABEL,relationName(),null,groupIndex);
            else if(eq(m,ContactsContract.CommonDataKinds.Im.CONTENT_ITEM_TYPE)) { String value=s(v,ContactsContract.CommonDataKinds.Im.DATA); if(value!=null) { String protocol=s(v,ContactsContract.CommonDataKinds.Im.PROTOCOL); prop(out,"IMPP",protocol!=null&&protocol.equals(String.valueOf(ContactsContract.CommonDataKinds.Im.PROTOCOL_JABBER))?"xmpp:"+value:value); } }
            else if(eq(m,ContactsContract.CommonDataKinds.SipAddress.CONTENT_ITEM_TYPE)) { String value=s(v,ContactsContract.CommonDataKinds.SipAddress.SIP_ADDRESS); if(value!=null)prop(out,"IMPP","sip:"+value); }
            else if(eq(m,ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE)) { Object id=v.get(ContactsContract.CommonDataKinds.GroupMembership.GROUP_ROW_ID); if(id instanceof Number && sourceGroupNames!=null) { String name=sourceGroupNames.get(((Number)id).longValue()); if(name!=null) prop(out,"CATEGORIES",name); } }
        }
        if(fullSizePhoto!=null&&fullSizePhoto.length>0) {
            String mediaType = normalizeImageMediaType(photoMediaType);
            if (mediaType == null) mediaType = detectPhotoMediaType(fullSizePhoto);
            Map<String,List<String>> params = new LinkedHashMap<>();
            if (mediaType != null) params.put("MEDIATYPE", Collections.singletonList(mediaType));
            out.add(new VCardModel.Property(null,"PHOTO",params,null,Collections.<String>emptyList(),fullSizePhoto));
        }
        return new VCardModel.Card(VCardModel.Version.V3_0,out);
    }

    private static String normalizeImageMediaType(String mediaType) {
        if (mediaType == null) return null;
        String normalized = mediaType.trim().toLowerCase(Locale.ROOT);
        return normalized.startsWith("image/") ? normalized : null;
    }

    private static String detectPhotoMediaType(byte[] bytes) {
        if (bytes.length >= 8 && (bytes[0] & 0xff) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') return "image/png";
        if (bytes.length >= 3 && (bytes[0] & 0xff) == 0xff && (bytes[1] & 0xff) == 0xd8 && (bytes[2] & 0xff) == 0xff) return "image/jpeg";
        if (bytes.length >= 6 && bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F') return "image/gif";
        if (bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F' && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') return "image/webp";
        if (bytes.length >= 2 && bytes[0] == 'B' && bytes[1] == 'M') return "image/bmp";
        return null;
    }

    private static void mapImpp(List<VCardModel.DataRow> rows,VCardModel.Property p) {
        String val=p.value; if(val==null)return; String lower=val.toLowerCase(Locale.ROOT);
        if(lower.startsWith("sip:")) add(rows,ContactsContract.CommonDataKinds.SipAddress.CONTENT_ITEM_TYPE,ContactsContract.CommonDataKinds.SipAddress.SIP_ADDRESS,val.substring(4));
        else if(lower.startsWith("xmpp:")) add(rows,ContactsContract.CommonDataKinds.Im.CONTENT_ITEM_TYPE,ContactsContract.CommonDataKinds.Im.DATA,val.substring(5),ContactsContract.CommonDataKinds.Im.PROTOCOL,ContactsContract.CommonDataKinds.Im.PROTOCOL_JABBER);
        else { String type=p.firstParameter("X-SERVICE-TYPE"); if(type!=null&&type.equalsIgnoreCase("sip")) add(rows,ContactsContract.CommonDataKinds.SipAddress.CONTENT_ITEM_TYPE,ContactsContract.CommonDataKinds.SipAddress.SIP_ADDRESS,val); }
    }
    private static Map<String,String> groupedLabels(VCardModel.Card card) { Map<String,String> map=new LinkedHashMap<>(); for(VCardModel.Property p:card.properties) if(p.name.equals("X-ABLABEL")&&p.group!=null&&p.value!=null&&!p.value.trim().isEmpty()) map.put(p.group,p.value.trim()); return map; }
    private static void typed(List<VCardModel.DataRow> out,VCardModel.Property p,String mime,String valueKey,int type,String typeKey,String labelKey,String primaryKey,String value,Map<String,String> labels,String typeLabel) { Map<String,Object> v=new LinkedHashMap<>(); put(v,valueKey,value); v.put(typeKey,type); String grouped=p.group==null?null:labels.get(p.group); String custom=grouped!=null?grouped:typeLabel; if(custom!=null){v.put(typeKey,ContactsContract.CommonDataKinds.BaseTypes.TYPE_CUSTOM);v.put(labelKey,custom);} if(primaryKey!=null&&pref(p))v.put(primaryKey,1); if(!v.isEmpty())out.add(new VCardModel.DataRow(mime,v)); }
    private static void label(Map<String,Object> v,VCardModel.Property p,Map<String,String> labels) { String l=p.group==null?null:labels.get(p.group); if(l!=null){v.put(ContactsContract.Data.DATA2,ContactsContract.CommonDataKinds.BaseTypes.TYPE_CUSTOM); v.put(ContactsContract.Data.DATA3,l);} }
    private static void preference(Map<String,Object> v,VCardModel.Property p,String key){if(pref(p))v.put(key,1);}
    private static void addressType(Map<String,Object> v,VCardModel.Property p){String t=firstNonPrefType(p); if("home".equalsIgnoreCase(t))v.put(ContactsContract.CommonDataKinds.StructuredPostal.TYPE,ContactsContract.CommonDataKinds.StructuredPostal.TYPE_HOME); else if("work".equalsIgnoreCase(t))v.put(ContactsContract.CommonDataKinds.StructuredPostal.TYPE,ContactsContract.CommonDataKinds.StructuredPostal.TYPE_WORK); else if(t!=null){v.put(ContactsContract.CommonDataKinds.StructuredPostal.TYPE,ContactsContract.CommonDataKinds.BaseTypes.TYPE_CUSTOM);v.put(ContactsContract.CommonDataKinds.StructuredPostal.LABEL,t);} else v.put(ContactsContract.CommonDataKinds.StructuredPostal.TYPE,ContactsContract.CommonDataKinds.StructuredPostal.TYPE_OTHER);}
    private static int phoneType(VCardModel.Property p){List<String> types=p.parameterValues("TYPE");boolean home=containsIgnoreCase(types,"home"),work=containsIgnoreCase(types,"work"),fax=containsIgnoreCase(types,"fax");if(fax)return home?ContactsContract.CommonDataKinds.Phone.TYPE_FAX_HOME:ContactsContract.CommonDataKinds.Phone.TYPE_FAX_WORK;if(home)return ContactsContract.CommonDataKinds.Phone.TYPE_HOME;if(work&&containsIgnoreCase(types,"cell"))return ContactsContract.CommonDataKinds.Phone.TYPE_WORK_MOBILE;if(work)return ContactsContract.CommonDataKinds.Phone.TYPE_WORK;if(containsIgnoreCase(types,"cell")||containsIgnoreCase(types,"mobile"))return ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE;if(containsIgnoreCase(types,"pager"))return ContactsContract.CommonDataKinds.Phone.TYPE_PAGER;if(containsIgnoreCase(types,"voice"))return ContactsContract.CommonDataKinds.Phone.TYPE_MAIN;return ContactsContract.CommonDataKinds.Phone.TYPE_OTHER;}
    private static int emailType(VCardModel.Property p){for(String t:p.parameterValues("TYPE")){if(t.equalsIgnoreCase("home"))return ContactsContract.CommonDataKinds.Email.TYPE_HOME;if(t.equalsIgnoreCase("work"))return ContactsContract.CommonDataKinds.Email.TYPE_WORK;if(t.equalsIgnoreCase("mobile"))return ContactsContract.CommonDataKinds.Email.TYPE_MOBILE;}return ContactsContract.CommonDataKinds.Email.TYPE_OTHER;}
    private static int websiteType(VCardModel.Property p){for(String t:p.parameterValues("TYPE")){if(t.equalsIgnoreCase("home"))return ContactsContract.CommonDataKinds.Website.TYPE_HOME;if(t.equalsIgnoreCase("work"))return ContactsContract.CommonDataKinds.Website.TYPE_WORK;if(t.equalsIgnoreCase("homepage"))return ContactsContract.CommonDataKinds.Website.TYPE_HOMEPAGE;if(t.equalsIgnoreCase("blog"))return ContactsContract.CommonDataKinds.Website.TYPE_BLOG;if(t.equalsIgnoreCase("profile"))return ContactsContract.CommonDataKinds.Website.TYPE_PROFILE;if(t.equalsIgnoreCase("ftp"))return ContactsContract.CommonDataKinds.Website.TYPE_FTP;}return ContactsContract.CommonDataKinds.Website.TYPE_OTHER;}
    private static String firstNonPrefType(VCardModel.Property p){for(String t:p.parameterValues("TYPE"))if(!t.equalsIgnoreCase("pref"))return t;return null;}
    private static String phoneCustomLabel(VCardModel.Property p){for(String t:p.parameterValues("TYPE"))if(!(t.equalsIgnoreCase("home")||t.equalsIgnoreCase("work")||t.equalsIgnoreCase("cell")||t.equalsIgnoreCase("mobile")||t.equalsIgnoreCase("pager")||t.equalsIgnoreCase("fax")||t.equalsIgnoreCase("voice")||t.equalsIgnoreCase("pref")))return t;return null;}
    private static String emailCustomLabel(VCardModel.Property p){for(String t:p.parameterValues("TYPE"))if(!(t.equalsIgnoreCase("home")||t.equalsIgnoreCase("work")||t.equalsIgnoreCase("internet")||t.equalsIgnoreCase("pref")))return t;return null;}
    private static String websiteCustomLabel(VCardModel.Property p){for(String t:p.parameterValues("TYPE"))if(!(t.equalsIgnoreCase("home")||t.equalsIgnoreCase("work")||t.equalsIgnoreCase("homepage")||t.equalsIgnoreCase("blog")||t.equalsIgnoreCase("profile")||t.equalsIgnoreCase("ftp")||t.equalsIgnoreCase("pref")))return t;return null;}
    private static String relationCustomLabel(VCardModel.Property p){String t=firstNonPrefType(p);if(t==null)return null;return relationType(p)==ContactsContract.CommonDataKinds.Relation.TYPE_RELATIVE&&!t.equalsIgnoreCase("relative")?t:null;}
    private static boolean containsIgnoreCase(List<String> values,String sought){for(String value:values)if(value.equalsIgnoreCase(sought))return true;return false;}
    private static int relationType(VCardModel.Property p){String t=p.firstParameter("TYPE");if(t==null)return ContactsContract.CommonDataKinds.Relation.TYPE_RELATIVE; String s=t.toLowerCase(Locale.ROOT); if(s.equals("assistant"))return ContactsContract.CommonDataKinds.Relation.TYPE_ASSISTANT; if(s.equals("brother"))return ContactsContract.CommonDataKinds.Relation.TYPE_BROTHER; if(s.equals("child"))return ContactsContract.CommonDataKinds.Relation.TYPE_CHILD; if(s.equals("domestic-partner"))return ContactsContract.CommonDataKinds.Relation.TYPE_DOMESTIC_PARTNER; if(s.equals("father"))return ContactsContract.CommonDataKinds.Relation.TYPE_FATHER; if(s.equals("friend"))return ContactsContract.CommonDataKinds.Relation.TYPE_FRIEND; if(s.equals("manager"))return ContactsContract.CommonDataKinds.Relation.TYPE_MANAGER; if(s.equals("mother"))return ContactsContract.CommonDataKinds.Relation.TYPE_MOTHER; if(s.equals("parent"))return ContactsContract.CommonDataKinds.Relation.TYPE_PARENT; if(s.equals("partner"))return ContactsContract.CommonDataKinds.Relation.TYPE_PARTNER; if(s.equals("referred-by"))return ContactsContract.CommonDataKinds.Relation.TYPE_REFERRED_BY; if(s.equals("sister"))return ContactsContract.CommonDataKinds.Relation.TYPE_SISTER; if(s.equals("spouse"))return ContactsContract.CommonDataKinds.Relation.TYPE_SPOUSE; if(s.equals("relative"))return ContactsContract.CommonDataKinds.Relation.TYPE_RELATIVE; return ContactsContract.CommonDataKinds.Relation.TYPE_RELATIVE; }
    private static boolean pref(VCardModel.Property p){for(String x:p.parameterValues("PREF")){try{int n=Integer.parseInt(x);if(n>=1&&n<=100)return true;}catch(NumberFormatException ignored){if("true".equalsIgnoreCase(x))return true;}}for(String x:p.parameterValues("TYPE"))if(x.equalsIgnoreCase("PREF"))return true;return false;}
    private static int emitTyped(List<VCardModel.Property> o,String name,Map<String,Object> v,String key,String typeKey,String labelKey,String[] names,List<String> components,int groupIndex){String value=s(v,key);if(value==null&&components==null)return groupIndex; Map<String,List<String>> params=new LinkedHashMap<>(); Object t=v.get(typeKey); if(t instanceof Number&&names!=null){int index=((Number)t).intValue();String tn=index>=0&&index<names.length?names[index]:null;if(tn!=null)params.put("TYPE",Arrays.asList(tn.split(",")));} if(number(v.get(ContactsContract.Data.IS_PRIMARY))==1)params.put("PREF",Collections.singletonList("1")); String custom=s(v,labelKey); String group=custom==null?null:"item"+(groupIndex+1); o.add(new VCardModel.Property(group,name,params,value,components==null?Collections.<String>emptyList():components,null)); if(custom!=null){Map<String,List<String>> lp=new LinkedHashMap<>();o.add(new VCardModel.Property(group,"X-ABLABEL",lp,custom,Collections.<String>emptyList(),null));groupIndex++;}return groupIndex;}
    private static String[] phoneName(){String[] a=new String[21];a[ContactsContract.CommonDataKinds.Phone.TYPE_HOME]="home";a[ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE]="cell";a[ContactsContract.CommonDataKinds.Phone.TYPE_WORK]="work";a[ContactsContract.CommonDataKinds.Phone.TYPE_WORK_MOBILE]="work,cell";a[ContactsContract.CommonDataKinds.Phone.TYPE_FAX_HOME]="home,fax";a[ContactsContract.CommonDataKinds.Phone.TYPE_FAX_WORK]="work,fax";a[ContactsContract.CommonDataKinds.Phone.TYPE_PAGER]="pager";a[ContactsContract.CommonDataKinds.Phone.TYPE_MAIN]="voice";return a;}
    private static String[] emailName(){String[] a=new String[8];a[ContactsContract.CommonDataKinds.Email.TYPE_HOME]="home";a[ContactsContract.CommonDataKinds.Email.TYPE_WORK]="work";a[ContactsContract.CommonDataKinds.Email.TYPE_MOBILE]="mobile";return a;}
    private static String[] postalName(){String[] a=new String[8];a[1]="home";a[2]="work";return a;}
    private static String[] websiteName(){String[] a=new String[8];a[ContactsContract.CommonDataKinds.Website.TYPE_HOMEPAGE]="homepage";a[ContactsContract.CommonDataKinds.Website.TYPE_BLOG]="blog";a[ContactsContract.CommonDataKinds.Website.TYPE_PROFILE]="profile";a[ContactsContract.CommonDataKinds.Website.TYPE_HOME]="home";a[ContactsContract.CommonDataKinds.Website.TYPE_WORK]="work";a[ContactsContract.CommonDataKinds.Website.TYPE_FTP]="ftp";a[ContactsContract.CommonDataKinds.Website.TYPE_OTHER]="other";return a;}
    private static String[] relationName(){String[] a=new String[15];a[1]="assistant";a[2]="brother";a[3]="child";a[4]="domestic-partner";a[5]="father";a[6]="friend";a[7]="manager";a[8]="mother";a[9]="parent";a[10]="partner";a[11]="referred-by";a[12]="sister";a[13]="spouse";a[14]="relative";return a;}
    private static VCardModel.Property struct(String n,List<String> c){StringBuilder b=new StringBuilder();for(int i=0;i<c.size();i++){if(i>0)b.append(';');if(c.get(i)!=null)b.append(c.get(i));}return new VCardModel.Property(null,n,Collections.<String,List<String>>emptyMap(),b.toString(),c,null);}
    private static void prop(List<VCardModel.Property> o,String n,String v){if(v!=null)o.add(new VCardModel.Property(null,n,Collections.<String,List<String>>emptyMap(),v,Collections.<String>emptyList(),null));}
    private static List<String> commaValues(String v){if(v==null)return Collections.emptyList();return Arrays.asList(v.split(","));}
    private static Long findGroup(Map<String,Long> m,String n){if(m==null)return null;for(Map.Entry<String,Long> e:m.entrySet())if(e.getKey().equalsIgnoreCase(n.trim()))return e.getValue();return null;}
    private static String at(List<String> c,int i){return c!=null&&c.size()>i?c.get(i):null;}
    private static String s(Map<String,Object> m,String k){Object v=m.get(k);return v==null?null:String.valueOf(v);}
    private static void put(Map<String,Object> m,String k,Object v){if(v!=null)m.put(k,v);}
    private static void add(List<VCardModel.DataRow> r,String mime,String k,Object v){if(v!=null){Map<String,Object> m=new LinkedHashMap<>();m.put(k,v);r.add(new VCardModel.DataRow(mime,m));}}
    private static void add(List<VCardModel.DataRow> r,String mime,String k,Object v,String k2,Object v2){Map<String,Object> m=new LinkedHashMap<>();put(m,k,v);put(m,k2,v2);if(!m.isEmpty())r.add(new VCardModel.DataRow(mime,m));}
    private static void row(List<VCardModel.DataRow> r,String mime,String k,Object v,String k2,Object v2,String k3,Object v3,String k4,Object v4,String k5,Object v5){Map<String,Object> m=new LinkedHashMap<>();put(m,k,v);put(m,k2,v2);put(m,k3,v3);put(m,k4,v4);put(m,k5,v5);if(!m.isEmpty())r.add(new VCardModel.DataRow(mime,m));}
    private static boolean eq(String a,String b){return b.equals(a);} private static boolean any(String...x){for(String s:x)if(s!=null&&!s.isEmpty())return true;return false;} private static String n(String s){return s==null?"":s;} private static int number(Object x){return x instanceof Number?((Number)x).intValue():0;}
}
