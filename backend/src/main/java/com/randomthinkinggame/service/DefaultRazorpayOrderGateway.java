package com.randomthinkinggame.service;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import org.json.JSONObject;
import org.springframework.stereotype.Component;

@Component
public class DefaultRazorpayOrderGateway implements RazorpayOrderGateway {

    @Override
    public String createOrder(String keyId, String keySecret, JSONObject orderRequest) throws RazorpayException {
        RazorpayClient client = new RazorpayClient(keyId, keySecret);
        Order order = client.orders.create(orderRequest);
        return order.get("id");
    }
}
