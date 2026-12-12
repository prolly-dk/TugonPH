package com.barangay.system;
import java.time.LocalDate;

public class ServiceRequest {
    private Long requestID;
    private Long userID;
    private String serviceType;
    private String serviceItem;
    private LocalDate dateFiled;
    private String status;
    private String rejectReason;

    public String getRejectReason() {
        return rejectReason;
    }

    public void setRejectReason(String rejectReason) {
        this.rejectReason = rejectReason;
    }

    public ServiceRequest(){

    }

    public ServiceRequest(Long requestID, Long userID, String serviceType, String serviceItem, LocalDate dateFilled, String status){
        this.requestID = requestID;
        this.userID = userID;
        this.serviceType = serviceType;
        this.serviceItem = serviceItem;
        this.dateFiled = dateFilled;
        this.status = status;
        
    }

    public Long getRequestID() {
        return requestID;
    }

    public void setRequestID(Long requestID) {
        this.requestID = requestID;
    }

    public Long getUserID() {
        return userID;
    }

    public void setUserID(Long userID) {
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

    public void setDateFiled(LocalDate dateFiled) {
        this.dateFiled = dateFiled;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

        
}
