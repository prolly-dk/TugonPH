package com.barangay.system;
import java.time.LocalDate;

public class ServiceRequest {
    private int requestID;
    private String userID;
    private String serviceType;
    private String serviceItem;
    private LocalDate dateFiled;
    private String status;

    public ServiceRequest(){

    }

    public ServiceRequest(int requestID, String userID, String serviceType, String serviceItem, LocalDate dateFilled, String status){
        this.requestID = requestID;
        this.userID = userID;
        this.serviceType = serviceType;
        this.serviceItem = serviceItem;
        this.dateFiled = dateFilled;
        this.status = status;
        
    }

    public int getRequestID() {
        return requestID;
    }

    public void setRequestID(int requestID) {
        this.requestID = requestID;
    }

    public String getUserID() {
        return userID;
    }

    public void setUserID(String userID) {
        this.userID = userID;
    }

    public String getServiceType() {
        return serviceType;
    }

    public void setServiceType(String serviceType) {
        this.serviceType = serviceType;
    }

    public String getServiceItem() {
        return serviceItem;
    }

    public void setServiceItem(String serviceItem) {
        this.serviceItem = serviceItem;
    }

    public LocalDate getDateFiled() {
        return dateFiled;
    }

    public void setDateFiled(LocalDate dateFilled) {
        this.dateFiled = dateFilled;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

        
}
