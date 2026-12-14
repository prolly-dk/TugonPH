package com.barangay.system;

public class Resident {

    private String brngyID;
    private String nameFirst;
    private String nameMiddle;
    private String nameLast;
    private String address;

    public Resident() {

    }

    public Resident(String brngyID, String nameFirst, String nameMiddle, String nameLast, String address) {
        this.brngyID = brngyID;
        this.nameFirst = nameFirst;
        this.nameMiddle = nameMiddle;
        this.nameLast = nameLast;
        this.address = address;
    }

    public String getBrngyID() {
        return brngyID;
    }

    public void setBrngyID(String brngyID) {
        this.brngyID = brngyID;
    }

    public String getNameFirst() {
        return nameFirst;
    }

    public void setNameFirst(String nameFirst) {
        this.nameFirst = nameFirst;
    }

    public String getNameMiddle() {
        return nameMiddle;
    }

    public void setNameMiddle(String nameMiddle) {
        this.nameMiddle = nameMiddle;
    }

    public String getNameLast() {
        return nameLast;
    }

    public void setNameLast(String nameLast) {
        this.nameLast = nameLast;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }
}
