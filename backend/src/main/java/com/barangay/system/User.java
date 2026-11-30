package com.barangay.system;

public class User {
    
    private String userID;
    private String authority;
    private String brngyID;
    private String emailAddress;
    private String phoneNumber;
    private String password;
    private String nameFB;
    private String nameFirst;
    private String nameMiddle;
    private String nameLast;
    private String address;

    public User(){

    }

    public User(String userID, String authority, String brngyID, String emailAddress, String phoneNumber, String password, String nameFB, String nameFirst, String nameMiddle, String nameLast, String address){
        this.userID = userID;
        this.authority = authority;
        this.brngyID  = brngyID;
        this.emailAddress  = emailAddress;
        this.phoneNumber  = phoneNumber;
        this.password  = password;
        this.nameFB  = nameFB;
        this.nameFirst  = nameFirst;
        this.nameMiddle  = nameMiddle;
        this.nameLast  = nameLast;
        this.address  = address;
    }

    public String getUserID() {
        return userID;
    }
    public void setUserID(String userID){
        this.userID = userID;
    }

    public String getAuthority() {
        return authority;
    }
    public void setAuthority(String authority){
        this.authority = authority;
    }

    public String getBrngyID() {
        return brngyID;
    }
    public void setBrngyID(String brngyID){
        this.brngyID = brngyID;
    }
    
    public String getEmailAddress() {
        return emailAddress;
    }
    public void setEmailAddress(String emailAddress){
        this.emailAddress = emailAddress;
    }
    
    public String getPhoneNumber() {
        return phoneNumber;
    }
    public void setPhoneNumber(String phoneNumber){
        this.phoneNumber = phoneNumber;
    }
    
    public String getPassword() {
        return password;
    }
    public void setPassword(String password){
        this.password = password;
    }
    
    public String getNameFB() {
        return nameFB;
    }
    public void setNameFB(String nameFB){
        this.nameFB = nameFB;
    }
    
    public String getNameFirst() {
        return nameFirst;
    }
    public void setNameFirst(String nameFirst){
        this.nameFirst = nameFirst;
    }
    
    public String getNameMiddle() {
        return nameMiddle;
    }
    public void setNameMiddle(String nameMiddle){
        this.nameMiddle = nameMiddle;
    }
    
    public String getNameLast() {
        return nameLast;
    }
    public void setNameLast(String nameLast){
        this.nameLast = nameLast;
    }
    
    public String getAddress() {
        return address;
    }
    public void setAddress(String address){
        this.address = address;
    }
}
