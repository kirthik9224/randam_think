package com.randomthinkinggame.service;

import com.razorpay.RazorpayException;
import org.json.JSONObject;

public interface RazorpayOrderGateway {
    String createOrder(String keyId, String keySecret, JSONObject orderRequest) throws RazorpayException;
}
